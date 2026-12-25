WITH new_permissions AS (
    INSERT INTO permissions (created_at, updated_at, permission_id, scope, code, description)
    SELECT CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, gen_random_uuid(), 'INSTITUTION', entry.code, entry.description
    FROM (VALUES
    ('institution:report-overview:read', 'Consultar indicadores generales de reportes'),
    ('institution:report-instruments:read', 'Consultar y exportar reportes por instrumento'),
    ('institution:report-teachers:read', 'Consultar y exportar reportes por docente'),
    ('institution:report-space-results:read', 'Consultar y exportar resultados por espacio curricular'),
    ('institution:report-student-history:read', 'Consultar y exportar trayectorias académicas'),
    ('institution:report-applications:read', 'Consultar y exportar reportes de inscripciones'),
    ('institution:report-demographics:read', 'Consultar y exportar reportes demográficos'),
    ('institution:course-enrollment:override-prerequisites', 'Autorizar excepciones de correlatividades')
    ) AS entry(code, description)
    ON CONFLICT (code) DO UPDATE
    SET description = EXCLUDED.description,
        updated_at = CURRENT_TIMESTAMP
    RETURNING permission_id
)
INSERT INTO role_permissions (role_id, permission_id)
SELECT roles.role_id, new_permissions.permission_id
FROM roles
CROSS JOIN new_permissions
WHERE roles.scope = 'INSTITUTION'
  AND roles.is_system
  AND roles.code = 'INSTITUTIONAL_AUTHORITY'
ON CONFLICT DO NOTHING;
