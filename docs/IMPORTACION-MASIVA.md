# Importación masiva de datos

Desde **Usuarios** o **Cursadas**, seleccioná **Importar** para abrir el modal del listado. Descargá una plantilla de la institución, completala y validá el archivo. Si la planilla tiene errores, el modal muestra las correcciones por fila. Seleccioná **Volver** para cargar y validar la planilla corregida. Con una planilla válida muestra los totales y los valores del archivo por fila, con su acción prevista. El resumen incluye los valores de la planilla y no completa campos con datos del padrón. Confirmá para aplicar el lote completo. Conservá el mismo archivo para reintentar una confirmación si se pierde la respuesta.

## Plantilla versión 3

Usá archivos `.xlsx` de hasta 5 MiB y completá las filas 2 a 2001. Conservá hojas, encabezados, orden y metadatos de la plantilla. Se ignoran las filas vacías. Las celdas de datos no admiten fórmulas, y el archivo no admite vínculos externos ni macros. Los encabezados y valores se comparan con el contrato y los catálogos vigentes de la institución.

| Hoja | Columnas |
| --- | --- |
| Personas | DNI, Nombre, Apellido, Fecha_nacimiento, Telefono, Nacionalidad, Correo |
| Cursadas | Estudiante, Curso, Clase, Asignacion_1 a Asignacion_7, Estado y hasta diez pares Evaluacion_N / Nota_N |

En **Personas**, escribí el DNI como texto de ocho dígitos para conservar ceros iniciales. Se acepta un número entero si ya tiene ocho dígitos. Para altas nuevas, completá nombre, apellido, fecha de nacimiento (fecha de Excel o texto `AAAA-MM-DD`), teléfono y nacionalidad. El correo es opcional. Si la persona ya existe, informá el DNI y solamente los campos que quieras verificar contra su registro. Nombre, apellido y teléfono se comparan como texto exacto después de recortar espacios. El correo se compara sin distinguir mayúsculas. Los DNIs repetidos bloquean el lote.

La operación garantiza un vínculo de estudiante activo. Para un vínculo nuevo, asigna el rol técnico de estudiante según las reglas de delegación cuando la persona no tiene cuenta ni invitación vigente. Las personas con acceso previo conservan sus permisos. La importación no crea cuentas ni envía invitaciones.

En **Cursadas**, elegí el estudiante por nombre y legajo (si tiene uno), el curso y la clase. Cada clase admite una asignación por día. Al cambiar curso o clase, borrá las opciones dependientes y volvé a elegirlas. El selector opcional de ciclo lectivo ofrece los ciclos con cursos disponibles para importar. Vía API también podés filtrar por trayecto. El curso se muestra por ciclo, trayecto, plan, espacio e instrumento cuando aplica. Si dos opciones tienen el mismo texto, se distinguen con un número. Las referencias internas se guardan en metadatos ocultos. Las celdas de carga tienen ajuste de texto. Las plantillas de las versiones 1 y 2 siguen siendo válidas con sus columnas originales.

El estado por defecto es **En curso** y requiere un estudiante activo, un curso activo y al menos una asignación. Los otros estados son **Pendiente de resultado**, **Regularizada**, **Promocionada**, **Aprobada**, **Desaprobada**, **Baja voluntaria** y **Baja administrativa**. Para esos estados se pueden elegir cursos cerrados, estudiantes inactivos y dejar las asignaciones en blanco.

Podés cargar de cero a diez notas por cursada, con valores de 1 a 10 y hasta dos decimales. Si omitís el nombre de la evaluación, se usa el número de su columna (por ejemplo, **Evaluación 2**). Las notas se guardan como borradores para cursadas en curso y se publican para cursadas históricas.

Una cursada existente se reutiliza cuando coinciden estado, clase, horarios y las notas informadas. Los horarios históricos pueden omitirse durante la comparación. Si hay una diferencia, corregí la planilla antes de importar. Una reinscripción en curso tras una baja aplica las reglas del alta manual. Las altas importadas figuran como **Importación masiva** en el historial y conservan el origen técnico `MANUAL`.

## Permisos

La autoridad institucional recibe los permisos nuevos a través de la sincronización habitual del catálogo. Para delegar la operación a un rol personalizado, agregá el permiso correspondiente y sus dependencias. Se mantienen las asignaciones de roles personalizadas.

| Tipo | Permiso | Dependencias |
| --- | --- | --- |
| Personas y estudiantes | `institution:people-student:import` | Crear y consultar personas, asignar y consultar roles. El alta del rol de estudiante exige poder delegar sus permisos. |
| Cursadas | `institution:course-enrollment:import` | Crear y consultar cursadas. El curso debe estar dentro del alcance autorizado tanto para importar como para crear. Cargar estados históricos requiere permiso para cambiar el estado académico o dar de baja, según el caso. Las notas requieren permiso para crear notas y, en cursadas históricas, para publicarlas. |

## Condiciones de ejecución

La API institucional V1 ofrece `GET /template`, `POST /validate` y `POST /confirm` bajo `/institutions/{institutionId}/data-imports/{type}`. Los tipos son `people-students` y `course-enrollments`. Para cursadas, `GET /years` lista los ciclos lectivos disponibles para el actor. Los POST reciben `file` en multipart. Confirmar también requiere `validationId`.

Ejemplos de diagnóstico de vista previa incluyen `DUPLICATE_DNI`, `INVALID_ASSIGNMENT` y `CAPACITY_EXCEEDED`. Cada error indica hoja, fila y campo. Cualquier error bloquea la confirmación. Una validación aprobada dura 30 minutos. Si los datos o la planilla cambian, se requiere una nueva validación. Un reintento del mismo lote confirmado recupera el recibo con la autorización vigente y no vuelve a escribir.

La confirmación procesa el archivo completo dentro de una sola transacción de negocio, incluido el recibo y la auditoría. Redis conserva metadatos temporales y huellas de comparación. El recibo conserva el actor, la institución, el tipo, el momento de confirmación, la huella y los conteos.
