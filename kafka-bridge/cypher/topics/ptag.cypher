// Tag ids get a "p" prefix because ptag and ctag ids overlap and Tag.id must be unique.
WITH __value AS row, 'p' + toString(__value.ptag_id) AS tagId
CALL (row, tagId) {
  WITH row, tagId WHERE toString(row.__deleted) = 'true'
  MATCH (tag:Tag {id: tagId})
  DETACH DELETE tag
}
CALL (row, tagId) {
  WITH row, tagId WHERE toString(row.__deleted) <> 'true'
  MERGE (tag:Tag {id: tagId})
  SET tag.type = 'puzzle', tag.name = toLower(trim(row.ptag_name))
}
