WITH __value AS row
CALL (row) {
  WITH row WHERE toString(row.__deleted) = 'true'
  MATCH (post:Post {id: row.post_id})
  DETACH DELETE post
}
CALL (row) {
  WITH row WHERE toString(row.__deleted) <> 'true'
  MERGE (post:Post {id: row.post_id})
  SET post.createdAt = datetime(row.post_createdat)
  MERGE (author:User {id: row.user_id})
  MERGE (author)-[:AUTHORS]->(post)
  WITH post, row
  // A comment is a post with a parent: it replies to the parent and belongs to no community.
  CALL (post, row) {
    WITH post, row WHERE row.post_parentid IS NOT NULL
    MERGE (parent:Post {id: row.post_parentid})
    MERGE (post)-[:REPLIES_TO]->(parent)
  }
  CALL (post, row) {
    WITH post, row WHERE row.post_parentid IS NULL AND row.comm_id IS NOT NULL
    MERGE (community:Community {id: row.comm_id})
    MERGE (post)-[:PART_OF]->(community)
  }
}
