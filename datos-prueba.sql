-- =====================================================================
-- Datos de prueba para el dashboard (HU-106).
-- Ejecutar en pgAdmin sobre la base educacion_para_todos, con el backend
-- ya arrancado al menos una vez (para que Hibernate haya creado las tablas).
-- Si ya hay colegios cargados, el script no hace nada (no duplica datos).
-- Todos los usuarios creados usan la MISMA contrasena que el admin.
-- =====================================================================
DO $$
DECLARE
    v_hash        text;
    v_rol_doc     bigint;
    v_rol_est     bigint;
    v_col1        bigint;
    v_col2        bigint;
    v_aulas       bigint[];
    v_aula        bigint;
    v_est         bigint;
    v_eval        bigint;
    v_eje         record;
    v_tema        record;
    v_habilidad   numeric;
    v_inicio      timestamp;
    v_estado      text;
    i             int;
    j             int;
    nombres   text[] := ARRAY['Lucia','Mateo','Valeria','Santiago','Camila','Diego','Sofia','Thiago',
                              'Mariana','Gabriel','Isabella','Joaquin','Ximena','Adrian','Renata','Bruno'];
    apellidos text[] := ARRAY['Quispe','Flores','Rojas','Huaman','Torres','Mendoza','Castillo','Ramos',
                              'Chavez','Vargas','Gutierrez','Paredes','Salazar','Ccori','Espinoza','Rivera'];
BEGIN
    IF EXISTS (SELECT 1 FROM colegios) THEN
        RAISE NOTICE 'Ya hay colegios cargados: no se insertan datos de prueba.';
        RETURN;
    END IF;

    PERFORM setseed(0.42);  -- mismos datos "aleatorios" cada vez

    SELECT password_hash INTO v_hash FROM usuarios WHERE email = 'admin@educacion.edu.pe';

    -- ---- Roles
    INSERT INTO roles (nombre_rol, descripcion_rol, fecha_creacion_rol, actualizado_en_rol)
    SELECT r, d, now(), now()
    FROM (VALUES ('DOCENTE', 'Docente de aula'), ('ESTUDIANTE', 'Estudiante')) AS t(r, d)
    WHERE NOT EXISTS (SELECT 1 FROM roles WHERE nombre_rol = t.r);
    SELECT id INTO v_rol_doc FROM roles WHERE nombre_rol = 'DOCENTE';
    SELECT id INTO v_rol_est FROM roles WHERE nombre_rol = 'ESTUDIANTE';

    -- ---- Colegios y aulas
    INSERT INTO colegios (nombre, direccion, distrito, fecha_creacion_colegio, actualizado_en_colegio)
    VALUES ('IE 2026 Jose Olaya', 'Av. Los Proceres 450', 'San Juan de Lurigancho', now(), now())
    RETURNING id INTO v_col1;
    INSERT INTO colegios (nombre, direccion, distrito, fecha_creacion_colegio, actualizado_en_colegio)
    VALUES ('IE Maria Parado de Bellido', 'Jr. Las Begonias 120', 'Villa El Salvador', now(), now())
    RETURNING id INTO v_col2;

    WITH nuevas AS (
        INSERT INTO aulas (grado, seccion, estado, id_colegio, fecha_creacion_aula, actualizado_en_aula)
        VALUES ('3ro', 'A', true, v_col1, now(), now()),
               ('3ro', 'B', true, v_col1, now(), now()),
               ('4to', 'A', true, v_col2, now(), now()),
               ('5to', 'A', true, v_col2, now(), now())
        RETURNING id
    )
    SELECT array_agg(id ORDER BY id) INTO v_aulas FROM nuevas;

    -- ---- Docentes (uno por colegio)
    INSERT INTO usuarios (nombre, apellido, email, password_hash, rol_id, aula_id, estado, fecha_registro, updated_at)
    VALUES ('Carmen', 'Lopez', 'docente1@educacion.edu.pe', v_hash, v_rol_doc, v_aulas[1], 'ACTIVO', now(), now()),
           ('Jorge', 'Palacios', 'docente2@educacion.edu.pe', v_hash, v_rol_doc, v_aulas[3], 'ACTIVO', now(), now());

    -- ---- Temas
    INSERT INTO temas (nombre, materia, created_at, updated_at) VALUES
        ('Fracciones', 'Matematica', now(), now()),
        ('Ecuaciones lineales', 'Matematica', now(), now()),
        ('Comprension lectora', 'Comunicacion', now(), now()),
        ('Ortografia', 'Comunicacion', now(), now()),
        ('Ecosistemas', 'Ciencia y Tecnologia', now(), now());

    -- ---- Ejercicios: 4 por tema (los @Lob de Postgres son large objects -> lo_from_bytea)
    FOR v_tema IN SELECT id, nombre FROM temas LOOP
        FOR j IN 1..4 LOOP
            INSERT INTO ejercicios (tema_id, enunciado, respuesta_correcta, nivel_dificultad,
                                    generado_por_ia, estado, created_at, updated_at)
            VALUES (v_tema.id,
                    lo_from_bytea(0, convert_to('Ejercicio ' || j || ' de ' || v_tema.nombre, 'UTF8')),
                    lo_from_bytea(0, convert_to('Respuesta ' || j, 'UTF8')),
                    ((j - 1) % 3) + 1, false, 'ACTIVO', now(), now());
        END LOOP;
    END LOOP;

    -- ---- Estudiantes: 16, repartidos en las 4 aulas
    FOR i IN 1..16 LOOP
        v_aula := v_aulas[((i - 1) % 4) + 1];
        INSERT INTO usuarios (nombre, apellido, email, password_hash, rol_id, aula_id, estado, fecha_registro, updated_at)
        VALUES (nombres[i], apellidos[i], 'estudiante' || i || '@educacion.edu.pe', v_hash, v_rol_est, v_aula,
                'ACTIVO', now() - interval '7 months', now())
        RETURNING id INTO v_est;

        -- "habilidad" del estudiante: probabilidad de acertar (algunos con dificultades)
        v_habilidad := CASE WHEN i % 5 = 0 THEN 0.30 ELSE 0.55 + random() * 0.40 END;

        -- 1 a 4 evaluaciones repartidas en los ultimos 6 meses
        FOR j IN 1..(1 + floor(random() * 4))::int LOOP
            v_inicio := now() - (random() * 175 || ' days')::interval;
            v_estado := CASE WHEN random() < 0.75 THEN 'FINALIZADA' ELSE 'EN_CURSO' END;

            INSERT INTO evaluaciones (estudiante_id, fecha_inicio, fecha_fin, estado)
            VALUES (v_est, v_inicio,
                    CASE WHEN v_estado = 'FINALIZADA' THEN v_inicio + interval '40 minutes' END,
                    v_estado)
            RETURNING id INTO v_eval;

            -- 6 respuestas por evaluacion sobre ejercicios al azar
            FOR v_eje IN SELECT id FROM ejercicios ORDER BY random() LIMIT 6 LOOP
                INSERT INTO detalles_evaluacion (evaluacion_id, ejercicio_id, respuesta, es_correcta, fecha_respuesta)
                VALUES (v_eval, v_eje.id, 'respuesta del estudiante', random() < v_habilidad,
                        v_inicio + (random() * 40 || ' minutes')::interval);
            END LOOP;
        END LOOP;

        -- Progreso en cada tema
        FOR v_tema IN SELECT id FROM temas LOOP
            INSERT INTO progresos (estudiante_id, tema_id, nivel_actual, porcentaje_avance, updated_at)
            VALUES (v_est, v_tema.id, 1 + floor(random() * 3)::int,
                    round(LEAST(100, v_habilidad * 100 * (0.6 + random() * 0.6))::numeric, 2), now());
        END LOOP;
    END LOOP;

    RAISE NOTICE 'Datos de prueba cargados: 2 colegios, 4 aulas, 2 docentes, 16 estudiantes.';
END $$;
