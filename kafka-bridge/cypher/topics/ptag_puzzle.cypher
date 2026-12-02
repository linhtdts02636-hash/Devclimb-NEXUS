WITH __value AS row, 'p' + toString(__value.ptag_id) AS tagId
CALL (row, tagId) {
  WITH row, tagId WHERE toString(row.__deleted) = 'true'
  MATCH (:Puzzle {id: row.puzz_id})-[tagged:TAGGED_WITH]->(:Tag {id: tagId})
  DELETE tagged
}
CALL (row, tagId) {
  WITH row, tagId WHERE toString(row.__deleted) <> 'true'
  MERGE (puzzle:Puzzle {id: row.puzz_id})
  MERGE (tag:Tag {id: tagId})
  ON CREATE SET tag.type = 'puzzle'
  MERGE (puzzle)-[:TAGGED_WITH]->(tag)
}
