// Tiền tố "t" tránh trùng Tag.id với ptag ("p") và ctag ("c") trong Neo4j.
WITH __value AS row, 't' + toString(__value.tag_id) AS tagId
CALL (row, tagId) {
  WITH row, tagId WHERE toString(row.__deleted) = 'true'
  MATCH (tag:Tag {id: tagId})
  DETACH DELETE tag
}
CALL (row, tagId) {
  WITH row, tagId WHERE toString(row.__deleted) <> 'true'
  MERGE (tag:Tag {id: tagId})
  SET tag.type = 'post', tag.name = toLower(trim(row.tag_name))
}
