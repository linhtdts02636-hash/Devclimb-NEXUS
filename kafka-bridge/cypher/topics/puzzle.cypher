WITH __value AS row
CALL (row) {
  WITH row WHERE toString(row.__deleted) = 'true'
  MATCH (puzzle:Puzzle {id: row.puzz_id})
  DETACH DELETE puzzle
}
CALL (row) {
  WITH row WHERE toString(row.__deleted) <> 'true'
  MERGE (puzzle:Puzzle {id: row.puzz_id})
  SET puzzle.difficulty = CASE row.puzz_difficulty WHEN 'EASY' THEN 1 WHEN 'MEDIUM' THEN 2 WHEN 'HARD' THEN 3 END,
      puzzle.createdAt = datetime(row.puzz_createdat)
  MERGE (author:User {id: row.user_id})
  MERGE (author)-[:CREATES]->(puzzle)
  MERGE (community:Community {id: row.comm_id})
  WITH puzzle, community
  OPTIONAL MATCH (puzzle)-[previousCommunity:PART_OF]->(otherCommunity:Community)
  WHERE otherCommunity <> community
  DELETE previousCommunity
  MERGE (puzzle)-[:PART_OF]->(community)
}
