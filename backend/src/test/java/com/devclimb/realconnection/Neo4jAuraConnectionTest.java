package com.devclimb.realconnection;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Config;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.Record;
import org.neo4j.driver.Session;
import org.neo4j.driver.SessionConfig;

// KH-RC-02. Chỉ chạy Cypher đọc trên Neo4j Aura thật; không ghi gì nên không cần dọn dẹp.
@Tag("real-connection")
class Neo4jAuraConnectionTest {

	private Driver driver;
	private Session session;

	@BeforeEach
	void connectToAura() {
		String uri = RealConnectionSettings.require("spring.neo4j.uri");
		String username = RealConnectionSettings.require("spring.neo4j.authentication.username");
		String password = RealConnectionSettings.require("spring.neo4j.authentication.password");
		String database = RealConnectionSettings.valueOf("spring.data.neo4j.database");
		driver = GraphDatabase.driver(uri, AuthTokens.basic(username, password),
				Config.builder().withConnectionTimeout(15, java.util.concurrent.TimeUnit.SECONDS).build());
		session = database == null ? driver.session()
				: driver.session(SessionConfig.builder().withDatabase(database).build());
	}

	@AfterEach
	void close() {
		if (session != null) {
			session.close();
		}
		if (driver != null) {
			driver.close();
		}
	}

	@Test
	void driverVerifiesConnectivityWithinTheTimeout() {
		driver.verifyConnectivity();

		assertThat(session.run("RETURN 1 AS one").single().get("one").asInt()).isEqualTo(1);
	}

	@Test
	void everyCoreLabelCanBeQueriedWithoutTypeOrTimeoutErrors() {
		for (String label : List.of("User", "Community", "Post", "Puzzle", "Tag")) {
			Record row = session.run("MATCH (n:`" + label + "`) RETURN count(n) AS total").single();

			assertThat(row.get("total").asLong()).as("count of :" + label).isGreaterThanOrEqualTo(0);
		}
	}

	@Test
	void constraintsListingRuns() {
		List<Record> constraints = session.run("SHOW CONSTRAINTS").list();

		assertThat(constraints).isNotNull();
	}

	@Test
	void queryDoesNotHangPastTheTransactionTimeout() {
		long startedAt = System.nanoTime();

		session.run("MATCH (n:User) RETURN n.id LIMIT 5").list();

		assertThat(Duration.ofNanos(System.nanoTime() - startedAt)).isLessThan(Duration.ofSeconds(30));
	}
}
