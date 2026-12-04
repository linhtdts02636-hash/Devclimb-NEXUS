// ===== Neo4j init schema (Neo4j 5.x) =====
// Run once, statement by statement (cypher-shell -f or Browser).

// ---------- Uniqueness constraints (also create backing indexes) ----------
CREATE CONSTRAINT user_id IF NOT EXISTS
FOR (n:User) REQUIRE n.id IS UNIQUE;

CREATE CONSTRAINT community_id IF NOT EXISTS
FOR (n:Community) REQUIRE n.id IS UNIQUE;

CREATE CONSTRAINT puzzle_id IF NOT EXISTS
FOR (n:Puzzle) REQUIRE n.id IS UNIQUE;

CREATE CONSTRAINT post_id IF NOT EXISTS
FOR (n:Post) REQUIRE n.id IS UNIQUE;

CREATE CONSTRAINT tag_id IF NOT EXISTS
FOR (n:Tag) REQUIRE n.id IS UNIQUE;

// One tag per (name, type). Normalize name (lowercase, trim) before writing.
CREATE CONSTRAINT tag_name_type IF NOT EXISTS
FOR (n:Tag) REQUIRE (n.name, n.type) IS UNIQUE;

// ---------- Node property indexes (scoring filters) ----------
CREATE INDEX puzzle_created_at IF NOT EXISTS
FOR (n:Puzzle) ON (n.createdAt);

CREATE INDEX puzzle_difficulty IF NOT EXISTS
FOR (n:Puzzle) ON (n.difficulty);

CREATE INDEX post_created_at IF NOT EXISTS
FOR (n:Post) ON (n.createdAt);

// ---------- Relationship property indexes ----------
CREATE INDEX reacts_to_is_liked IF NOT EXISTS
FOR ()-[r:REACTS_TO]-() ON (r.isLiked);

CREATE INDEX submits_is_solved IF NOT EXISTS
FOR ()-[r:SUBMITS]-() ON (r.isSolved);

CREATE INDEX belongs_to_is_owner IF NOT EXISTS
FOR ()-[r:BELONGS_TO]-() ON (r.isOwner);

// ---------- Rules Neo4j can't enforce (do in app code) ----------
// - Tag.type in ("puzzle", "community", "post"), and must match the
//   node type pointing to it.
// - Exactly one BELONGS_TO {isOwner: true} per Community.
// - One SUBMITS edge per (User, Puzzle); isSolved only flips false -> true.
//   Use: MERGE (u)-[s:SUBMITS]->(p)
//        ON CREATE SET s.isSolved = $solved
//        ON MATCH  SET s.isSolved = s.isSolved OR $solved
// - One REACTS_TO edge per (User, Post).
// - Puzzle and Post have at most 1 PART_OF; comments (Posts with
//   REPLIES_TO) have none.
// - Attach tags with:
//   MERGE (t:Tag {name: toLower(trim($name)), type: $type})
//     ON CREATE SET t.id = $id
