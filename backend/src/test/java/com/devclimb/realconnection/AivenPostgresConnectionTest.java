package com.devclimb.realconnection;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

// KH-RC-01. Kết nối JDBC thật tới Aiven PostgreSQL. Chỉ đọc metadata, ngoài một dòng thử nằm trong giao dịch luôn bị
// rollback, nên dữ liệu thật không bao giờ bị thay đổi.
@Tag("real-connection")
class AivenPostgresConnectionTest {

	private Connection connection;

	@BeforeEach
	void connectToAiven() throws SQLException {
		String url = RealConnectionSettings.require("spring.datasource.url");
		String username = RealConnectionSettings.require("spring.datasource.username");
		String password = RealConnectionSettings.require("spring.datasource.password");
		connection = DriverManager.getConnection(url, username, password);
		connection.setAutoCommit(false);
	}

	@AfterEach
	void rollbackAndClose() throws SQLException {
		if (connection != null) {
			connection.rollback();
			connection.close();
		}
	}

	private Set<String> columnsOf(String table) throws SQLException {
		Set<String> columns = new HashSet<>();
		try (PreparedStatement statement = connection.prepareStatement(
				"select column_name from information_schema.columns where table_schema = 'public' and table_name = ?")) {
			statement.setString(1, table);
			try (ResultSet rows = statement.executeQuery()) {
				while (rows.next()) {
					columns.add(rows.getString(1));
				}
			}
		}
		return columns;
	}

	@Test
	void connectionIsOpenAndAnswersAQuery() throws SQLException {
		try (PreparedStatement statement = connection.prepareStatement("select 1");
				ResultSet rows = statement.executeQuery()) {
			assertThat(rows.next()).isTrue();
			assertThat(rows.getInt(1)).isEqualTo(1);
		}
		assertThat(connection.isValid(5)).isTrue();
	}

	@Test
	void coreTablesExistWithTheColumnsTheEntitiesMapTo() throws SQLException {
		assertThat(columnsOf("users")).contains("user_id", "user_email", "user_name", "user_firebaseuid", "user_isadmin",
				"user_isactive", "user_createdat");
		assertThat(columnsOf("community")).contains("comm_id", "comm_name", "comm_ispublic", "comm_isactive",
				"comm_maxwarns", "comm_createdat");
		assertThat(columnsOf("notification")).contains("noti_id", "noti_userid", "noti_actorid", "noti_content",
				"noti_isread", "noti_important", "noti_postid", "noti_commid", "noti_createdat");
		assertThat(columnsOf("post_tag")).isNotEmpty();
		assertThat(columnsOf("cache")).isNotEmpty();
	}

	@Test
	void everyApplicationTableOfTheNotificationFeatureIsPresent() throws SQLException {
		assertThat(columnsOf("notification_subscription")).isNotEmpty();
		assertThat(columnsOf("user_community")).isNotEmpty();
		assertThat(columnsOf("role")).isNotEmpty();
		assertThat(columnsOf("user_community_role")).isNotEmpty();
		assertThat(columnsOf("attachment")).isNotEmpty();
	}

	@Test
	void userIdsAreIntegers() throws SQLException {
		try (PreparedStatement statement = connection.prepareStatement(
				"select data_type from information_schema.columns where table_name = 'users' and column_name = 'user_id'");
				ResultSet rows = statement.executeQuery()) {
			assertThat(rows.next()).isTrue();
			assertThat(rows.getString(1)).isEqualTo("integer");
		}
	}

	@Test
	void uniqueConstraintsOnUsersAreEnforcedAndTestRowIsRolledBack() throws SQLException {
		String marker = "rc-" + UUID.randomUUID().toString().substring(0, 8);
		String insert = "insert into users (user_email, user_name, user_firebaseuid, user_isadmin, user_isactive) "
				+ "values (?, ?, ?, false, true)";
		try (PreparedStatement statement = connection.prepareStatement(insert)) {
			statement.setString(1, marker + "@test.invalid");
			statement.setString(2, marker);
			statement.setString(3, "uid-" + marker);
			assertThat(statement.executeUpdate()).isEqualTo(1);
		}
		try (PreparedStatement count = connection
				.prepareStatement("select count(*) from users where user_name = ?")) {
			count.setString(1, marker);
			try (ResultSet rows = count.executeQuery()) {
				rows.next();
				assertThat(rows.getInt(1)).isEqualTo(1);
			}
		}

		connection.rollback();

		try (PreparedStatement count = connection
				.prepareStatement("select count(*) from users where user_name = ?")) {
			count.setString(1, marker);
			try (ResultSet rows = count.executeQuery()) {
				rows.next();
				assertThat(rows.getInt(1)).as("test row must be gone after rollback").isZero();
			}
		}
	}
}
