WITH __value AS row, 't' + toString(__value.tag_id) AS tagId
CALL (row, tagId) {
  WITH row, tagId WHERE toString(row.__deleted) = 'true'
  MATCH (:Post {id: row.post_id})-[tagged:TAGGED_WITH]->(:Tag {id: tagId})
  DELETE tagged
}
CALL (row, tagId) {
  WITH row, tagId WHERE toString(row.__deleted) <> 'true'
  MERGE (post:Post {id: row.post_id})
  MERGE (tag:Tag {id: tagId})
  ON CREATE SET tag.type = 'post'
  MERGE (post)-[:TAGGED_WITH]->(tag)
}
