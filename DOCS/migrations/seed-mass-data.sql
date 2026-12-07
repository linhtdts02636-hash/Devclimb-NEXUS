-- Seed dữ liệu quy mô lớn: 500 user, 1000 community, 2000 puzzle, 500 contest, 3000 post kèm tag và tương tác.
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
    i integer;
BEGIN
    -- 1. Tạo pool tag cho puzzle (ptag), community (ctag) và post (tag).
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

    -- 2. Tạo 500 user với firebaseuid giả lập duy nhất để không cần tạo tài khoản Firebase thật.
    -- Dùng ON CONFLICT DO NOTHING kết hợp SELECT lại để script chạy lại nhiều lần vẫn an toàn (idempotent).
    v_user_ids := ARRAY[]::integer[];
    FOR i IN 1..500 LOOP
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

    -- 3. Tạo 1000 cộng đồng; mỗi cộng đồng có 1 chủ sở hữu luân phiên trong 500 user, kèm thành viên phụ.
    v_comm_ids := ARRAY[]::integer[];
    FOR i IN 1..1000 LOOP
        INSERT INTO public.community (comm_name, comm_shoutout, comm_ispublic, comm_isactive)
        VALUES (
            format('seed-community-%s', lpad(i::text, 4, '0')),
            format('Sample community #%s for recommendation testing.', i),
            true,
            true
        )
        ON CONFLICT (comm_name) DO NOTHING;

        SELECT comm_id INTO v_comm_id
        FROM public.community
        WHERE comm_name = format('seed-community-%s', lpad(i::text, 4, '0'));

        v_comm_ids := array_append(v_comm_ids, v_comm_id);

        v_uid := v_user_ids[1 + ((i - 1) % array_length(v_user_ids, 1))];
        INSERT INTO public.user_community (user_id, comm_id, ucom_isowner)
        VALUES (v_uid, v_comm_id, true)
        ON CONFLICT DO NOTHING;

        -- Thêm 2 thành viên thường cho mỗi cộng đồng để tạo độ phủ đồ thị.
        INSERT INTO public.user_community (user_id, comm_id, ucom_isowner)
        VALUES
            (v_user_ids[1 + (i % array_length(v_user_ids, 1))], v_comm_id, false),
            (v_user_ids[1 + ((i + 7) % array_length(v_user_ids, 1))], v_comm_id, false)
        ON CONFLICT DO NOTHING;

        INSERT INTO public.ctag_community (ctag_id, comm_id)
        VALUES
            (v_ctag_ids[1 + ((i - 1) % array_length(v_ctag_ids, 1))], v_comm_id),
            (v_ctag_ids[1 + (i % array_length(v_ctag_ids, 1))], v_comm_id)
        ON CONFLICT DO NOTHING;
    END LOOP;

    -- 4. Tạo 2000 puzzle phân bổ đều qua 500 tác giả, 1000 cộng đồng và 3 độ khó.
    v_puzz_ids := ARRAY[]::integer[];
    FOR i IN 1..2000 LOOP
        v_uid := v_user_ids[1 + ((i - 1) % array_length(v_user_ids, 1))];
        v_comm_id := v_comm_ids[1 + ((i - 1) % array_length(v_comm_ids, 1))];
        v_diff := CASE (i % 3)
            WHEN 1 THEN 'EASY'::public.puzz_difficulty_enum
            WHEN 2 THEN 'MEDIUM'::public.puzz_difficulty_enum
            ELSE 'HARD'::public.puzz_difficulty_enum
        END;

        INSERT INTO public.puzzle (user_id, comm_id, puzz_title, puzz_content, puzz_createdat, puzz_difficulty)
        VALUES (
            v_uid,
            v_comm_id,
            format('Seed Puzzle #%s: Algorithm Practice', i),
            format('Solve seed puzzle #%s with optimal time and space complexity.', i),
            now() - ((i % 60) || ' days')::interval,
            v_diff
        )
        RETURNING puzz_id INTO v_puzz_id;

        v_puzz_ids := array_append(v_puzz_ids, v_puzz_id);

        INSERT INTO public.ptag_puzzle (ptag_id, puzz_id)
        VALUES
            (v_ptag_ids[1 + ((i - 1) % array_length(v_ptag_ids, 1))], v_puzz_id),
            (v_ptag_ids[1 + (i % array_length(v_ptag_ids, 1))], v_puzz_id)
        ON CONFLICT DO NOTHING;
    END LOOP;

    -- 5. Tạo 500 contest (40 cuộc thi sắp diễn ra/đang mở cho thanh bên phải, 460 cuộc thi đã kết thúc).
    FOR i IN 1..500 LOOP
        v_comm_id := v_comm_ids[1 + ((i - 1) % array_length(v_comm_ids, 1))];
        IF i <= 40 THEN
            INSERT INTO public.contest (comm_id, cont_title, cont_content, cont_start, cont_end)
            VALUES (
                v_comm_id,
                format('Seed Upcoming Contest #%s', i),
                format('Scheduled practice contest #%s.', i),
                now() + (i || ' hours')::interval,
                now() + ((i + 2) || ' hours')::interval
            );
        ELSE
            INSERT INTO public.contest (comm_id, cont_title, cont_content, cont_start, cont_end)
            VALUES (
                v_comm_id,
                format('Seed Past Contest #%s', i),
                format('Completed practice contest #%s.', i),
                now() - ((i + 2) || ' days')::interval,
                now() - (i || ' days')::interval
            );
        END IF;
    END LOOP;

    -- 6. Tạo 3000 bài viết gốc (post_parentid IS NULL) phân bổ qua 500 tác giả và 1000 cộng đồng, kèm post_tag.
    v_post_ids := ARRAY[]::integer[];
    FOR i IN 1..3000 LOOP
        v_uid := v_user_ids[1 + ((i - 1) % array_length(v_user_ids, 1))];
        v_comm_id := v_comm_ids[1 + ((i - 1) % array_length(v_comm_ids, 1))];

        INSERT INTO public.post (user_id, comm_id, post_parentid, post_title, post_content, post_createdat)
        VALUES (
            v_uid,
            v_comm_id,
            NULL,
            format('Seed Post #%s: Notes on puzzle-solving patterns', i),
            format('Sharing observations from practice round #%s on time complexity and edge cases.', i),
            now() - ((i % 30) || ' days')::interval
        )
        RETURNING post_id INTO v_post_id;

        v_post_ids := array_append(v_post_ids, v_post_id);

        INSERT INTO public.post_tag (tag_id, post_id)
        VALUES
            (v_post_tag_ids[1 + ((i - 1) % array_length(v_post_tag_ids, 1))], v_post_id),
            (v_post_tag_ids[1 + (i % array_length(v_post_tag_ids, 1))], v_post_id)
        ON CONFLICT DO NOTHING;
    END LOOP;

    -- 7. Tạo ~1500 quan hệ follow giữa 500 user.
    FOR i IN 1..1500 LOOP
        v_uid := v_user_ids[1 + ((i - 1) % array_length(v_user_ids, 1))];
        v_other_uid := v_user_ids[1 + ((i * 7) % array_length(v_user_ids, 1))];
        IF v_uid <> v_other_uid THEN
            INSERT INTO public.follow (foll_followerid, foll_followeeid)
            VALUES (v_uid, v_other_uid)
            ON CONFLICT DO NOTHING;
        END IF;
    END LOOP;

    -- 8. Tạo ~3000 lượt thích bài viết.
    FOR i IN 1..3000 LOOP
        v_post_id := v_post_ids[1 + ((i - 1) % array_length(v_post_ids, 1))];
        v_uid := v_user_ids[1 + ((i * 3) % array_length(v_user_ids, 1))];
        INSERT INTO public.reaction (post_id, user_id, reac_type)
        VALUES (v_post_id, v_uid, 'LIKE'::public.reac_type_enum)
        ON CONFLICT DO NOTHING;
    END LOOP;

    -- 9. Tạo ~3000 lượt nộp bài nếu bảng language đã có ngôn ngữ lập trình (tránh lỗi khóa ngoại ở môi trường chưa seed language).
    SELECT lang_id INTO v_lang_id FROM public.language ORDER BY lang_id LIMIT 1;
    IF v_lang_id IS NOT NULL THEN
        FOR i IN 1..3000 LOOP
            v_puzz_id := v_puzz_ids[1 + ((i - 1) % array_length(v_puzz_ids, 1))];
            v_uid := v_user_ids[1 + ((i * 5) % array_length(v_user_ids, 1))];
            INSERT INTO public.submission (puzz_id, user_id, lang_id, subm_code, subm_status, subm_time)
            VALUES (
                v_puzz_id,
                v_uid,
                v_lang_id,
                '// seeded submission',
                CASE WHEN i % 2 = 0 THEN 'ACCEPTED'::public.subm_status_enum ELSE 'WRONG_ANSWER'::public.subm_status_enum END,
                50 + (i % 200)
            );
        END LOOP;
    END IF;

    -- 10. Nếu user_id = 2 tồn tại, gắn thêm một số kết nối mẫu để trang /home có dữ liệu cá nhân hóa ngay.
    IF EXISTS (SELECT 1 FROM public.users WHERE user_id = 2) THEN
        FOR i IN 1..20 LOOP
            INSERT INTO public.user_community (user_id, comm_id, ucom_isowner)
            VALUES (2, v_comm_ids[i], false)
            ON CONFLICT DO NOTHING;
        END LOOP;

        FOR i IN 1..25 LOOP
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
            FOR i IN 1..20 LOOP
                INSERT INTO public.submission (puzz_id, user_id, lang_id, subm_code, subm_status, subm_time)
                VALUES (v_puzz_ids[i], 2, v_lang_id, '// seeded solved', 'ACCEPTED'::public.subm_status_enum, 42);
            END LOOP;
        END IF;
    END IF;
END $$;

COMMIT;
