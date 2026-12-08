// Tag ids get a "c" prefix because ptag and ctag ids overlap and Tag.id must be unique.
WITH __value AS row, 'c' + toString(__value.ctag_id) AS tagId
CALL (row, tagId) {
  WITH row, tagId WHERE toString(row.__deleted) = 'true'
  MATCH (tag:Tag {id: tagId})
  DETACH DELETE tag
}
CALL (row, tagId) {
  WITH row, tagId WHERE toString(row.__deleted) <> 'true'
  MERGE (tag:Tag {id: tagId})
  SET tag.type = 'community', tag.name = toLower(trim(row.ctag_name))
}
