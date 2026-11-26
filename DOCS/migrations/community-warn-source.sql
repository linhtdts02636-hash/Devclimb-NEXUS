-- Gắn cảnh cáo với bài viết (hoặc bình luận) gây ra nó.
-- Bình luận cũng là một dòng trong bảng post (post_parentid), nên một cột cwarn_postid là đủ cho cả hai.
ALTER TABLE c_warn
    ADD COLUMN cwarn_postid integer REFERENCES post (post_id) ON DELETE SET NULL,
    ADD COLUMN cwarn_posttitle varchar(255);
