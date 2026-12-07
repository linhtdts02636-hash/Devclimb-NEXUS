-- Seed dữ liệu mẫu (~992 dòng tổng cộng, idempotent cho mọi bảng) phục vụ kiểm thử gợi ý trang chủ.
-- Chạy trực tiếp trên PostgreSQL; kafka-bridge sẽ tự động đồng bộ sang Neo4j.
BEGIN;

DO $$
DECLARE
    v_user_ids integer[];
    v_comm_ids integer[];
    v_puzz_ids integer[];
    v_post_ids integer[];
    v_ptag_ids integer[];
    v_ctag_ids integer[];
    v_post_tag_ids integer[];
    v_lang_id integer;
    v_uid integer;
    v_other_uid integer;
    v_comm_id integer;
    v_puzz_id integer;
    v_post_id integer;
    v_diff public.puzz_difficulty_enum;
    v_title text;
    v_subm_code text;
    i integer;
BEGIN
    -- 1. Tạo pool tag cho puzzle (ptag), community (ctag) và post (tag) [32 dòng].
    INSERT INTO public.ptag (ptag_name)
    VALUES
        ('arrays'), ('hash-map'), ('two-pointers'), ('dp'),
        ('graphs'), ('binary-search'), ('trees'), ('greedy'),
        ('math'), ('strings'), ('sorting'), ('recursion')
    ON CONFLICT (ptag_name) DO NOTHING;

    SELECT array_agg(ptag_id ORDER BY ptag_id) INTO v_ptag_ids FROM public.ptag;

    INSERT INTO public.ctag (ctag_name)
    VALUES
        ('algorithms'), ('interview-prep'), ('competitive'), ('java'),
        ('python'), ('system-design'), ('beginners'), ('weekly-practice')
    ON CONFLICT (ctag_name) DO NOTHING;

    SELECT array_agg(ctag_id ORDER BY ctag_id) INTO v_ctag_ids FROM public.ctag;

    INSERT INTO public.tag (tag_name)
    VALUES
        ('java'), ('python'), ('interview-prep'), ('complexity'),
        ('spring-boot'), ('contest-editorial'), ('algorithms'), ('debugging'),
        ('vue'), ('postgresql'), ('neo4j'), ('system-design')
    ON CONFLICT (tag_name) DO NOTHING;

    SELECT array_agg(tag_id ORDER BY tag_id) INTO v_post_tag_ids FROM public.tag;

    -- 2. Tạo 50 user với firebaseuid giả lập duy nhất để không cần tạo tài khoản Firebase thật [50 dòng].
    v_user_ids := ARRAY[]::integer[];
    FOR i IN 1..50 LOOP
        INSERT INTO public.users (user_email, user_name, user_firebaseuid, user_isadmin, user_bio, user_isactive)
        VALUES (
            format('seed.user.%s@devclimb.local', lpad(i::text, 3, '0')),
            format('seed_dev_%s', lpad(i::text, 3, '0')),
            format('seed-firebase-uid-%s', lpad(i::text, 3, '0')),
            false,
            format('Seeded developer #%s practicing algorithms on DevClimb.', i),
            true
        )
        ON CONFLICT (user_email) DO NOTHING;

        SELECT user_id INTO v_uid
        FROM public.users
        WHERE user_email = format('seed.user.%s@devclimb.local', lpad(i::text, 3, '0'));

        v_user_ids := array_append(v_user_ids, v_uid);
    END LOOP;

    -- 3. Tạo 60 cộng đồng, mỗi cộng đồng có 1 chủ sở hữu + 1 thành viên thường + 1 ctag [60 + 120 + 60 = 240 dòng].
    v_comm_ids := ARRAY[]::integer[];
    FOR i IN 1..60 LOOP
        INSERT INTO public.community (comm_name, comm_shoutout, comm_ispublic, comm_isactive, comm_maxwarns)
        VALUES (
            format('seed-community-%s', lpad(i::text, 4, '0')),
            format('Sample community #%s for recommendation testing.', i),
            true,
            true,
            3
        )
        ON CONFLICT (comm_name) DO NOTHING;

        SELECT comm_id INTO v_comm_id
        FROM public.community
        WHERE comm_name = format('seed-community-%s', lpad(i::text, 4, '0'));

        v_comm_ids := array_append(v_comm_ids, v_comm_id);

        v_uid := v_user_ids[1 + ((i - 1) % array_length(v_user_ids, 1))];
        INSERT INTO public.user_community (user_id, comm_id, ucom_isowner, ucom_ismember, ucom_isbanned)
        VALUES
            (v_uid, v_comm_id, true, true, false),
            (v_user_ids[1 + (i % array_length(v_user_ids, 1))], v_comm_id, false, true, false)
        ON CONFLICT DO NOTHING;

        INSERT INTO public.ctag_community (ctag_id, comm_id)
        VALUES (v_ctag_ids[1 + ((i - 1) % array_length(v_ctag_ids, 1))], v_comm_id)
        ON CONFLICT DO NOTHING;
    END LOOP;

    -- 4. Tạo 100 puzzle (idempotent theo tiêu đề) và gắn 1 ptag mỗi puzzle [100 + 100 = 200 dòng].
    v_puzz_ids := ARRAY[]::integer[];
    FOR i IN 1..100 LOOP
        v_uid := v_user_ids[1 + ((i - 1) % array_length(v_user_ids, 1))];
        v_comm_id := v_comm_ids[1 + ((i - 1) % array_length(v_comm_ids, 1))];
        v_diff := CASE (i % 3)
            WHEN 1 THEN 'EASY'::public.puzz_difficulty_enum
            WHEN 2 THEN 'MEDIUM'::public.puzz_difficulty_enum
            ELSE 'HARD'::public.puzz_difficulty_enum
        END;
        v_title := format('Seed Puzzle #%s: Algorithm Practice', i);

        SELECT puzz_id INTO v_puzz_id
        FROM public.puzzle
        WHERE puzz_title = v_title
        ORDER BY puzz_id
        LIMIT 1;

        IF v_puzz_id IS NULL THEN
            INSERT INTO public.puzzle (user_id, comm_id, puzz_title, puzz_content, puzz_createdat, puzz_difficulty)
            VALUES (
                v_uid,
                v_comm_id,
                v_title,
                format('Solve seed puzzle #%s with optimal time and space complexity.', i),
                now() - ((i % 30) || ' days')::interval,
                v_diff
            )
            RETURNING puzz_id INTO v_puzz_id;
        END IF;

        v_puzz_ids := array_append(v_puzz_ids, v_puzz_id);

        INSERT INTO public.ptag_puzzle (ptag_id, puzz_id)
        VALUES (v_ptag_ids[1 + ((i - 1) % array_length(v_ptag_ids, 1))], v_puzz_id)
        ON CONFLICT DO NOTHING;
    END LOOP;

    -- 5. Tạo 30 contest (10 sắp diễn ra, 20 đã kết thúc; idempotent theo tiêu đề) [30 dòng].
    FOR i IN 1..30 LOOP
        v_comm_id := v_comm_ids[1 + ((i - 1) % array_length(v_comm_ids, 1))];
        IF i <= 10 THEN
            v_title := format('Seed Upcoming Contest #%s', i);
            IF NOT EXISTS (SELECT 1 FROM public.contest WHERE cont_title = v_title) THEN
                INSERT INTO public.contest (comm_id, cont_title, cont_content, cont_start, cont_end)
                VALUES (
                    v_comm_id,
                    v_title,
                    format('Scheduled practice contest #%s.', i),
                    now() + (i || ' hours')::interval,
                    now() + ((i + 2) || ' hours')::interval
                );
            END IF;
        ELSE
            v_title := format('Seed Past Contest #%s', i);
            IF NOT EXISTS (SELECT 1 FROM public.contest WHERE cont_title = v_title) THEN
                INSERT INTO public.contest (comm_id, cont_title, cont_content, cont_start, cont_end)
                VALUES (
                    v_comm_id,
                    v_title,
                    format('Completed practice contest #%s.', i),
                    now() - ((i + 2) || ' days')::interval,
                    now() - (i || ' days')::interval
                );
            END IF;
        END IF;
    END LOOP;

    -- 6. Tạo 120 bài viết gốc (idempotent theo tiêu đề) kèm 1 post_tag mỗi bài [120 + 120 = 240 dòng].
    v_post_ids := ARRAY[]::integer[];
    FOR i IN 1..120 LOOP
        v_uid := v_user_ids[1 + ((i - 1) % array_length(v_user_ids, 1))];
        v_comm_id := v_comm_ids[1 + ((i - 1) % array_length(v_comm_ids, 1))];
        v_title := format('Seed Post #%s: Notes on puzzle-solving patterns', i);

        SELECT post_id INTO v_post_id
        FROM public.post
        WHERE post_title = v_title
        ORDER BY post_id
        LIMIT 1;

        IF v_post_id IS NULL THEN
            INSERT INTO public.post (user_id, comm_id, post_parentid, post_title, post_content, post_createdat, post_ispinned)
            VALUES (
                v_uid,
                v_comm_id,
                NULL,
                v_title,
                format('Sharing observations from practice round #%s on time complexity and edge cases.', i),
                now() - ((i % 21) || ' days')::interval,
                false
            )
            RETURNING post_id INTO v_post_id;
        END IF;

        v_post_ids := array_append(v_post_ids, v_post_id);

        INSERT INTO public.post_tag (tag_id, post_id)
        VALUES (v_post_tag_ids[1 + ((i - 1) % array_length(v_post_tag_ids, 1))], v_post_id)
        ON CONFLICT DO NOTHING;
    END LOOP;

    -- 7. Tạo tối đa 50 quan hệ follow giữa 50 user [50 dòng].
    FOR i IN 1..50 LOOP
        v_uid := v_user_ids[1 + ((i - 1) % array_length(v_user_ids, 1))];
        v_other_uid := v_user_ids[1 + ((i * 7) % array_length(v_user_ids, 1))];
        IF v_uid <> v_other_uid THEN
            INSERT INTO public.follow (foll_followerid, foll_followeeid)
            VALUES (v_uid, v_other_uid)
            ON CONFLICT DO NOTHING;
        END IF;
    END LOOP;

    -- 8. Tạo 50 lượt thích bài viết [50 dòng].
    FOR i IN 1..50 LOOP
        v_post_id := v_post_ids[1 + ((i - 1) % array_length(v_post_ids, 1))];
        v_uid := v_user_ids[1 + ((i * 3) % array_length(v_user_ids, 1))];
        INSERT INTO public.reaction (post_id, user_id, reac_type)
        VALUES (v_post_id, v_uid, 'LIKE'::public.reac_type_enum)
        ON CONFLICT DO NOTHING;
    END LOOP;

    -- 9. Tạo 50 lượt nộp bài (idempotent theo subm_code) nếu đã có language [50 dòng].
    SELECT lang_id INTO v_lang_id FROM public.language ORDER BY lang_id LIMIT 1;
    IF v_lang_id IS NOT NULL THEN
        FOR i IN 1..50 LOOP
            v_puzz_id := v_puzz_ids[1 + ((i - 1) % array_length(v_puzz_ids, 1))];
            v_uid := v_user_ids[1 + ((i * 5) % array_length(v_user_ids, 1))];
            v_subm_code := format('// seeded submission #%s', i);

            IF NOT EXISTS (SELECT 1 FROM public.submission WHERE subm_code = v_subm_code) THEN
                INSERT INTO public.submission (puzz_id, user_id, lang_id, subm_code, subm_status, subm_time)
                VALUES (
                    v_puzz_id,
                    v_uid,
                    v_lang_id,
                    v_subm_code,
                    CASE WHEN i % 2 = 0 THEN 'ACCEPTED'::public.subm_status_enum ELSE 'WRONG_ANSWER'::public.subm_status_enum END,
                    50 + (i % 200)
                );
            END IF;
        END LOOP;
    END IF;

    -- 10. Nếu user_id = 2 tồn tại, gắn 10 mẫu mỗi loại (10 cộng đồng, 10 follow, 10 follower, 10 like, 10 solved) [50 dòng].
    IF EXISTS (SELECT 1 FROM public.users WHERE user_id = 2) THEN
        FOR i IN 1..10 LOOP
            INSERT INTO public.user_community (user_id, comm_id, ucom_isowner, ucom_ismember, ucom_isbanned)
            VALUES (2, v_comm_ids[i], false, true, false)
            ON CONFLICT DO NOTHING;

            IF v_user_ids[i] <> 2 THEN
                INSERT INTO public.follow (foll_followerid, foll_followeeid)
                VALUES (2, v_user_ids[i])
                ON CONFLICT DO NOTHING;
            END IF;

            IF v_user_ids[i + 15] <> 2 THEN
                INSERT INTO public.follow (foll_followerid, foll_followeeid)
                VALUES (v_user_ids[i + 15], 2)
                ON CONFLICT DO NOTHING;
            END IF;

            INSERT INTO public.reaction (post_id, user_id, reac_type)
            VALUES (v_post_ids[i], 2, 'LIKE'::public.reac_type_enum)
            ON CONFLICT DO NOTHING;
        END LOOP;

        IF v_lang_id IS NOT NULL THEN
            FOR i IN 1..10 LOOP
                v_subm_code := format('// seeded solved for user 2 #%s', i);
                IF NOT EXISTS (SELECT 1 FROM public.submission WHERE subm_code = v_subm_code) THEN
                    INSERT INTO public.submission (puzz_id, user_id, lang_id, subm_code, subm_status, subm_time)
                    VALUES (v_puzz_ids[i], 2, v_lang_id, v_subm_code, 'ACCEPTED'::public.subm_status_enum, 42);
                END IF;
            END LOOP;
        END IF;
    END IF;
END $$;

COMMIT;
