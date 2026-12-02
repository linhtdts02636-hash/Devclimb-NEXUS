WITH __value AS row, 'c' + toString(__value.ctag_id) AS tagId
CALL (row, tagId) {
  WITH row, tagId WHERE toString(row.__deleted) = 'true'
  MATCH (:Community {id: row.comm_id})-[tagged:TAGGED_WITH]->(:Tag {id: tagId})
  DELETE tagged
}
CALL (row, tagId) {
  WITH row, tagId WHERE toString(row.__deleted) <> 'true'
  MERGE (community:Community {id: row.comm_id})
  MERGE (tag:Tag {id: tagId})
  ON CREATE SET tag.type = 'community'
  MERGE (community)-[:TAGGED_WITH]->(tag)
}
