// One SUBMITS edge per (user, puzzle) keeps Aura Free under its relationship cap.
// Deleted submissions are ignored: the edge cannot be recomputed without the other submissions.
WITH __value AS row
WHERE toString(row.__deleted) <> 'true'
MERGE (user:User {id: row.user_id})
MERGE (puzzle:Puzzle {id: row.puzz_id})
MERGE (user)-[submits:SUBMITS]->(puzzle)
SET submits.isSolved = coalesce(submits.isSolved, false) OR row.subm_status = 'ACCEPTED'
