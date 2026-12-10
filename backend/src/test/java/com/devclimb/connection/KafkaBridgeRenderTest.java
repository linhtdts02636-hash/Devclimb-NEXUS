package com.devclimb.connection;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.Record;
import org.neo4j.driver.Session;
import org.neo4j.driver.SessionConfig;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// KH-RC-03. render-connector-configs.mjs chạy trong một bản sao tạm của thư mục kafka-bridge (kèm .env thật) để không
// đụng tới generated/ trong repo; nội dung sinh ra chứa mật khẩu nên chỉ được kiểm tra cấu trúc, không bao giờ in ra.
// Phần đồng bộ chỉ đọc: so id của vài dòng Postgres với node Neo4j tương ứng, không đẩy sự kiện thử nên không có dữ
// liệu thử nào cần xoá.
@Tag("real-connection")
class KafkaBridgeRenderTest {

	private static final Path BRIDGE = Path.of("..", "kafka-bridge");

	private Path workingCopy;

	@BeforeEach
	void copyBridgeToATemporaryFolder() throws IOException {
		RealConnectionSettings.assumeOrFail(Files.exists(BRIDGE.resolve(".env")), "kafka-bridge/.env is not present");
		workingCopy = Files.createTempDirectory("kafka-bridge-render");
		Files.copy(BRIDGE.resolve("render-connector-configs.mjs"), workingCopy.resolve("render-connector-configs.mjs"));
		Files.copy(BRIDGE.resolve(".env"), workingCopy.resolve(".env"));
		copyDirectory(BRIDGE.resolve("connectors"), workingCopy.resolve("connectors"));
		copyDirectory(BRIDGE.resolve("cypher"), workingCopy.resolve("cypher"));
	}

	@AfterEach
	void removeTemporaryFolder() throws IOException {
		if (workingCopy != null) {
			try (Stream<Path> paths = Files.walk(workingCopy)) {
				paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
			}
		}
	}

	private static void copyDirectory(Path source, Path target) throws IOException {
		try (Stream<Path> paths = Files.walk(source)) {
			for (Path path : (Iterable<Path>) paths::iterator) {
				Path destination = target.resolve(source.relativize(path).toString());
				if (Files.isDirectory(path)) {
					Files.createDirectories(destination);
				} else {
					Files.copy(path, destination, StandardCopyOption.REPLACE_EXISTING);
				}
			}
		}
	}

	private int render() throws Exception {
		Process process = new ProcessBuilder("node", "render-connector-configs.mjs").directory(workingCopy.toFile())
				.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
		assertThat(process.waitFor(60, TimeUnit.SECONDS)).as("render script finished in time").isTrue();
		return process.exitValue();
	}

	@Test
	void renderProducesValidConnectorJsonForBothDirections() throws Exception {
		assertThat(render()).isZero();
		ObjectMapper mapper = new ObjectMapper();

		JsonNode source = mapper.readTree(workingCopy.resolve("generated/postgres-source.json").toFile());
		JsonNode sink = mapper.readTree(workingCopy.resolve("generated/neo4j-sink.json").toFile());

		assertThat(source.isObject()).isTrue();
		assertThat(source.size()).isGreaterThan(3);
		assertThat(source.toString()).doesNotContain("${");
		assertThat(sink.isObject()).isTrue();
		assertThat(sink.toString()).doesNotContain("${");
		List<String> tables = new ArrayList<>();
		for (String table : List.of("users", "community", "post", "puzzle", "ptag", "ctag", "tag", "post_tag")) {
			tables.add("public." + table);
		}
		String includeList = source.toString();
		for (String table : tables) {
			assertThat(includeList).as("source includes " + table).contains(table);
		}
	}

	@Test
	void everySourceTableHasACypherFileInTheSinkMap() throws Exception {
		assertThat(render()).isZero();
		JsonNode sink = new ObjectMapper().readTree(workingCopy.resolve("generated/neo4j-sink.json").toFile());
		String sinkText = sink.toString();

		for (String table : List.of("users", "community", "puzzle", "post", "follow", "user_community", "reaction",
				"submission")) {
			assertThat(sinkText).as("cypher mapping for " + table).contains(".public." + table);
		}
	}

	@Test
	void renderFailsClearlyWhenTheEnvironmentFileIsMissing() throws Exception {
		Files.delete(workingCopy.resolve(".env"));

		assertThat(render()).isNotZero();
		assertThat(Files.exists(workingCopy.resolve("generated"))).isFalse();
	}

	@Test
	void sampleOfPostgresIdsMatchesIntegerIdsOfTheSyncedNeo4jNodes() throws SQLException {
		String url = RealConnectionSettings.require("spring.datasource.url");
		String neo4jUri = RealConnectionSettings.require("spring.neo4j.uri");
		List<Integer> userIds = new ArrayList<>();
		try (Connection connection = DriverManager.getConnection(url,
				RealConnectionSettings.require("spring.datasource.username"),
				RealConnectionSettings.require("spring.datasource.password"));
				PreparedStatement statement = connection.prepareStatement("select user_id from users order by user_id limit 10");
				ResultSet rows = statement.executeQuery()) {
			while (rows.next()) {
				userIds.add(rows.getInt(1));
			}
		}
		assertThat(userIds).as("Postgres users to compare").isNotEmpty();

		String database = RealConnectionSettings.valueOf("spring.data.neo4j.database");
		try (Driver driver = GraphDatabase.driver(neo4jUri,
				AuthTokens.basic(RealConnectionSettings.require("spring.neo4j.authentication.username"),
						RealConnectionSettings.require("spring.neo4j.authentication.password")));
				Session session = database == null ? driver.session()
						: driver.session(SessionConfig.builder().withDatabase(database).build())) {
			List<Record> nodes = session.run("MATCH (user:User) WHERE user.id IN $ids RETURN user.id AS id",
					Map.of("ids", userIds)).list();

			List<Integer> syncedIds = new ArrayList<>();
			for (Record node : nodes) {
				assertThat(node.get("id").type().name()).isEqualTo("INTEGER");
				syncedIds.add(node.get("id").asInt());
			}
			assertThat(syncedIds).as("Postgres user ids missing from Neo4j (sync broken?)")
					.containsExactlyInAnyOrderElementsOf(userIds);
		}
	}

	@Test
	void everySyncedNodeHasAnIntegerIdLikeThePostgresKey() {
		String neo4jUri = RealConnectionSettings.require("spring.neo4j.uri");
		String database = RealConnectionSettings.valueOf("spring.data.neo4j.database");
		SoftAssertions allLabels = new SoftAssertions();
		try (Driver driver = GraphDatabase.driver(neo4jUri,
				AuthTokens.basic(RealConnectionSettings.require("spring.neo4j.authentication.username"),
						RealConnectionSettings.require("spring.neo4j.authentication.password")));
				Session session = database == null ? driver.session()
						: driver.session(SessionConfig.builder().withDatabase(database).build())) {
		for (String label : List.of("User", "Community", "Post", "Puzzle")) {
			Map<String, Long> countByIdType = new TreeMap<>();
			session.run("MATCH (n:`" + label + "`) RETURN valueType(n.id) AS idType, count(*) AS total").list()
					.forEach(row -> countByIdType.put(row.get("idType").asString(), row.get("total").asLong()));

			allLabels.assertThat(countByIdType).as(":" + label + " has synced nodes").isNotEmpty();
			allLabels.assertThat(countByIdType.keySet())
					.as(":" + label + " id types (type -> node count): " + countByIdType).isSubsetOf("INTEGER NOT NULL");
		}
		allLabels.assertAll();
		}
	}
}
