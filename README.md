# Gestión Empresarial · Backend

API REST de un sistema de gestión para empresas peruanas: personal y asistencia, planillas, ventas con facturación electrónica, compras, pagos y tributos (IGV).

Frontend (Angular): [Gesti-n_Empresarial_Frontend](https://github.com/SHEILAJPM/Gesti-n_Empresarial_Frontend)

## Tecnologías

- Java 21 y Spring Boot 4 (Web MVC, Data JPA, Security, Validation)
- PostgreSQL en [Neon](https://neon.tech), con el esquema versionado por Flyway
- H2 para trabajar sin internet y para los tests
- Facturación electrónica con [APISUNAT](https://apisunat.com) o un simulador local de SUNAT
- Consulta de DNI (RENIEC) y RUC (SUNAT) con [Decolecta](https://decolecta.com)

## Módulos

| Módulo | Qué hace |
|---|---|
| Personal | Ficha del trabajador, cese y reactivación, asistencia y documentos con vencimiento |
| Portal del trabajador | Cada trabajador marca su entrada y salida desde el celular: debe estar dentro del radio de la sede y tomarse una foto con su ubicación, la fecha y la hora impresas. Ve sus marcaciones, sus fotos y sus boletas |
| Planillas | Cálculo mensual de ONP, AFP y EsSalud (con base mínima de EsSalud y tope de la prima AFP) y retención de renta de 5ta categoría. RRHH la genera y Contabilidad la aprueba, lo que crea los pagos |
| Ventas y clientes | Facturas (RUC) y boletas (DNI) con detalle por líneas (productos del catálogo o escritas a mano), IGV, pago al contado o al crédito en cuotas, observaciones, anulación y envío del comprobante electrónico |
| Productos | Catálogo de productos y servicios (código, descripción, unidad SUNAT, precio sin IGV y stock mínimo) para armar los comprobantes |
| Inventario | Stock de cada producto y su kárdex (entradas, salidas y saldo). Las ventas descuentan solas y no se emiten si falta stock; la anulación y las notas de crédito por anulación o devolución lo regresan (nunca más de lo vendido). Almacén registra el inventario inicial, los ingresos por compra (vinculados a la factura del proveedor), las salidas (mermas, consumo interno, devoluciones al proveedor) y los conteos físicos, que solo registran la diferencia. Avisa el stock bajo y exporta el kárdex a CSV. Los servicios (ZZ, HUR) no manejan stock y las guías no lo mueven |
| Notas de crédito y débito | Corrigen facturas y boletas aceptadas por SUNAT (series FC01/BC01 y FD01/BD01, motivos de los catálogos 09 y 10): anulación, devolución total o por ítem, descuentos, intereses. Una nota de crédito no puede superar el saldo del comprobante y el resumen tributario las descuenta o suma |
| Cuentas por cobrar | Cobros de las ventas al crédito (medio de pago y n.° de operación) aplicados a la cuota más antigua; cuotas pagadas, parciales o vencidas con días de atraso; deuda por cliente. Las notas de crédito rebajan y las de débito suman |
| Guías de remisión | Guía remitente (serie T001) para trasladar mercadería: motivo (catálogo 20), partida y llegada con ubigeo, peso y bultos, transporte propio (placa y conductor) o contratado (RUC del transportista). Se crea desde una venta o como traslado independiente |
| Compras y proveedores | Facturas de compra para el crédito fiscal |
| Tributario | IGV configurable, resumen mensual (débito, crédito e IGV por pagar) y simulador |
| Pagos | Pagos programados a trabajadores y proveedores |
| Panel | Métricas generales del negocio |
| Consultas | Autocompleta el nombre por DNI y la razón social y dirección por RUC |
| Tareas | RRHH, Contabilidad, Administración y el administrador asignan tareas (prioridad y fecha límite) a cualquier trabajador activo. El trabajador las ve en su portal, las empieza y las termina con un comentario |
| Vacaciones y permisos | El trabajador pide vacaciones (30 días al año, con saldo), descanso médico o permisos con o sin goce; RRHH aprueba (o rechaza con motivo) y también registra ausencias ya aprobadas para justificar faltas. No se permiten cruces de fechas |
| Planilla con asistencia | Al generarla se pueden descontar las faltas injustificadas y los permisos sin goce (sueldo / 30 por día) y las tardanzas (sueldo / 30 / 8 / 60 por minuto), según las marcaciones y el horario de cada trabajador (turno propio o el de la sede). Los días con ausencia aprobada con goce se pagan |
| Vacaciones según ley | D. Leg. 713 y D. Leg. 1405: 30 días por año completo de servicio desde la fecha de ingreso, récord vacacional (210 días efectivos en jornada de 5 días, 260 en 6), plazo de un año para gozarlos (si no, indemnización), y máximo 15 días en partes de menos de 7. Rol vacacional por trabajador y alertas a RRHH: plazo por vencer o vencido y derecho ganado sin programar |
| Descanso médico | Exige adjuntar el certificado médico o el CITT de EsSalud (PDF, JPG o PNG, hasta 5 MB; se revisa el contenido real del archivo). Marca cuando pasa de 20 días en el año (desde el día 21 subsidia EsSalud) |
| Verificación facial | El trabajador registra su rostro con consentimiento expreso (dato biométrico, Ley 29733) y RRHH lo aprueba. Al marcar, el navegador calcula el descriptor facial (face-api.js) y el servidor lo compara con el de referencia: distancia < 0.5 → verificada; si no coincide, no se detecta el rostro o no hay referencia, queda pendiente y no cuenta para la asistencia ni la planilla hasta que RRHH la revise con las dos fotos |
| Despachos | Almacén ya no ve ventas, clientes ni precios: tiene su lista de pedidos por despachar con productos y cantidades (`/api/despachos`) y arma la guía desde ahí |
| Bitácora | Registra cada cambio hecho por la API (POST, PUT, PATCH, DELETE) y cada intento de inicio de sesión: usuario, fecha, ruta, resultado e IP. Solo la consulta el administrador |
| Avisos | Campana con los pendientes de cada rol: documentos vencidos, solicitudes por aprobar, planillas en borrador, pagos y cuotas vencidas, stock bajo, ventas por despachar, tareas y boletas nuevas |
| Reportes de ventas | Ventas por vendedor (cada comprobante guarda quién lo emitió) y por producto; ventas con mercadería sin guía para Almacén |
| Olvidé mi contraseña | Pedido público desde el login que le llega al administrador; al restablecer la clave queda atendido. No revela si la cuenta existe |

## Requisitos

- JDK 21
- Maven no hace falta: el proyecto trae el wrapper (`mvnw` / `mvnw.cmd`)

## Puesta en marcha

### Opción 1: con la base de datos de Neon

1. Copia `.env.example` como `.env` y completa `DATABASE_URL` y `DATABASE_URL_UNPOOLED` con los datos de tu proyecto en Neon. Si tienes la CLI de Neon, puedes generarlo con `neon env pull --file .env -s postgres`.
2. Arranca la aplicación:

   ```bash
   ./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
   ```

Flyway crea o actualiza las tablas al arrancar.

### Opción 2: sin internet (perfil `local`)

Usa una base H2 guardada en `data/` con el mismo esquema y datos de ejemplo para recorrer los flujos de cada rol: clientes, proveedores, compras y ventas, cinco trabajadores (uno con la ficha incompleta), documentos vencidos y por vencer, la sede (Plaza de Armas de Lima, radio de 300 m) productos con stock (uno bajo el mínimo y otro agotado), marcaciones de octubre y noviembre con faltas y tardanzas, un turno propio, vacaciones y permisos (aprobados y por aprobar) y tareas asignadas:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

La consola de H2 queda en <http://localhost:8080/h2-console> (JDBC URL `jdbc:h2:file:./data/desarrollo_web_local`, usuario `sa`, sin clave).

La API queda en <http://localhost:8080>.

## Variables de entorno (`.env`)

`.env` nunca se sube al repositorio. Son obligatorias la base de datos y, en una base nueva, al menos `ADMIN_PASSWORD`.

| Variable | Para qué sirve |
|---|---|
| `DATABASE_URL` | Conexión de la aplicación (pooled) |
| `DATABASE_URL_UNPOOLED` | Conexión directa para las migraciones de Flyway |
| `ADMIN_PASSWORD`, `RRHH_PASSWORD`, `CONTABILIDAD_PASSWORD`, `ADMINISTRACION_PASSWORD` | Contraseñas de los usuarios iniciales. Ver [Autenticación y roles](#autenticación-y-roles) |
| `APISUNAT_PERSONA_ID`, `APISUNAT_PERSONA_TOKEN` | Credenciales de APISUNAT. Sin ellas se usa el simulador local de SUNAT |
| `EMISOR_RUC`, `EMISOR_RAZON_SOCIAL` | Empresa que emite los comprobantes |
| `DECOLECTA_TOKEN` | Token para consultar DNI y RUC. Se crea gratis en <https://decolecta.com/profile>. Sin él, el resto del sistema funciona y la consulta responde 503 |
| `JWT_SECRET` | Clave para firmar las sesiones (mínimo 32 caracteres). Sin ella se usa una temporal y las sesiones se cierran al reiniciar |
| `JWT_HORAS` | Horas que dura una sesión (por defecto 8) |
| `CORS_ORIGENES` | URLs del frontend que pueden llamar a la API, separadas por coma (por defecto `http://localhost:4200`) |
| `PLANILLA_UIT`, `PLANILLA_RMV`, `PLANILLA_RMA` | UIT del año, remuneración mínima vital y remuneración máxima asegurable (SBS). Actualizarlas cuando cambien |
| `FOTOS_RETENCION_DIAS` | Días que se guardan las fotos de asistencia (por defecto 180; 0 = siempre). La marcación se conserva sin la imagen |
| `FACTURACION_BAJA_REINTENTO`, `FACTURACION_BAJA_REINTENTO_CRON` | Reintento automático de bajas SUNAT pendientes (por defecto activo, cada 10 minutos) |
| `VENTAS_IDEMPOTENCIA_RETENCION_HORAS`, `VENTAS_IDEMPOTENCIA_LIMPIEZA_CRON` | Retención de las claves de idempotencia de ventas (por defecto 48 h) y hora de limpieza |

## Autenticación y roles

El frontend inicia sesión con `POST /api/auth/login` (`{ "usuario", "clave" }`) y recibe un JWT que envía en cada petición como `Authorization: Bearer <token>`. El token vence a las 8 horas, y si el administrador desactiva la cuenta deja de servir de inmediato. Para Postman, curl o los tests también se acepta HTTP Basic (`Authorization: Basic <usuario:clave en Base64>`). `GET /api/auth/me` devuelve el usuario, su rol y, si lo tiene, el trabajador vinculado.

Al arrancar por primera vez se crean estos usuarios, solo si no existen y solo si su contraseña está en `.env`:

| Usuario | Rol | Variable con la contraseña |
|---|---|---|
| `admin` | ADMIN | `ADMIN_PASSWORD` |
| `rrhh1` | RRHH | `RRHH_PASSWORD` |
| `contabilidad1` | CONTABILIDAD | `CONTABILIDAD_PASSWORD` |
| `administracion1` | ADMINISTRACION | `ADMINISTRACION_PASSWORD` |

Las contraseñas no están en el código. En el perfil `local` (base H2 en tu computadora) se usan las de desarrollo: `Admin123`, `Rrhh123`, `Conta123` y `AdminArea123`. Ese perfil crea además una cuenta por cada rol del personal, ligada a su ficha de los datos de ejemplo:

| Usuario | Clave | Rol | Ficha |
|---|---|---|---|
| `vendedor1` | `Vende123` | VENDEDOR | Rosa Quispe Huamán |
| `almacen1` | `Almacen123` | ALMACEN | Miguel Torres Salazar |
| `trabajador1` | `Trabaja123` | TRABAJADOR | Ana Flores Ramírez |

Los roles `TRABAJADOR`, `VENDEDOR` y `ALMACEN` son del personal: cada cuenta va vinculada a la ficha de un trabajador y usa el portal (`/api/mi/**`). Además, `VENDEDOR` emite boletas y facturas, registra clientes nuevos y emite guías; `ALMACEN` lleva el inventario (ingresos, salidas y conteos), consulta ventas, clientes y productos y emite guías de remisión. Al iniciar sesión, Almacén entra directo a Inventario y el vendedor a Ventas.

| Recurso | Consultar | Modificar |
|---|---|---|
| Personal, asistencia y documentos | ADMIN, RRHH (la lista de personal también CONTABILIDAD) | ADMIN, RRHH |
| Clientes, ventas y productos | ADMIN, CONTABILIDAD, ADMINISTRACION, VENDEDOR | Emitir venta y registrar cliente: ADMIN, ADMINISTRACION, VENDEDOR · editar o borrar clientes y productos: ADMIN, ADMINISTRACION · anular venta: ADMIN, CONTABILIDAD |
| Notas de crédito y débito | ADMIN, CONTABILIDAD, ADMINISTRACION | ADMIN, CONTABILIDAD, ADMINISTRACION |
| Inventario y kárdex | ADMIN, ADMINISTRACION, CONTABILIDAD, ALMACEN, VENDEDOR (las compras para vincular ingresos: ADMIN, ADMINISTRACION, ALMACEN) | ADMIN, ADMINISTRACION, ALMACEN |
| Guías de remisión | ADMIN, ADMINISTRACION, CONTABILIDAD, ALMACEN, VENDEDOR | ADMIN, ADMINISTRACION, ALMACEN, VENDEDOR |
| Proveedores y compras | ADMIN, ADMINISTRACION, CONTABILIDAD | ADMIN, ADMINISTRACION, CONTABILIDAD |
| Planillas | ADMIN, RRHH, CONTABILIDAD | Generar: ADMIN, RRHH · Aprobar: ADMIN, CONTABILIDAD |
| Pagos | ADMIN, CONTABILIDAD | ADMIN, CONTABILIDAD |
| Tributario | ADMIN, CONTABILIDAD | Cambiar la tasa del IGV: ADMIN |
| Sede (ubicación para marcar) | ADMIN, RRHH | ADMIN |
| Consulta de DNI/RUC | ADMIN, RRHH, CONTABILIDAD, ADMINISTRACION | — |
| Portal del trabajador | Cualquier usuario autenticado con ficha vinculada | — |
| Usuarios, panel y lo demás | ADMIN | ADMIN |

## Endpoints

Todos devuelven JSON. Los errores tienen siempre la misma forma: `{ timestamp, status, error, mensaje, path, errores }`.

| Recurso | Endpoints |
|---|---|
| Sesión | `POST /api/auth/login`, `GET /api/auth/me`, `PUT /api/auth/clave` (cambiar la propia) |
| Personal | `GET/POST /api/personal`, `GET/PUT/DELETE /api/personal/{id}`, `GET /api/personal/area/{area}`, `PATCH /api/personal/{id}/cesar`, `PATCH /api/personal/{id}/reactivar` |
| Asistencia | `GET /api/asistencia`, `POST /api/asistencia/marcar`, `GET /api/asistencia/trabajador/{id}`, `GET /api/asistencia/intentos`, `GET /api/asistencia/resumen?anio=&mes=`, `GET /api/asistencia/fotos/{fotoId}` |
| Documentos | `GET/POST /api/documentos`, `GET /api/documentos/trabajador/{id}`, `GET /api/documentos/proximos-a-vencer`, `GET /api/documentos/vencidos` |
| Portal | `GET /api/mi/perfil`, `GET/POST /api/mi/asistencia`, `GET /api/mi/asistencia/{id}/foto`, `GET /api/mi/boletas` |
| Sede | `GET/PUT /api/sede` |
| Planillas | `GET /api/planillas`, `GET/DELETE /api/planillas/{id}`, `POST /api/planillas/generar`, `PATCH /api/planillas/{id}/aprobar` |
| Pagos | `GET/POST /api/pagos`, `GET /api/pagos/pendientes`, `PUT /api/pagos/{id}/pagar`, `GET /api/pagos/trabajador/{id}`, `GET /api/pagos/proveedor/{id}` |
| Clientes | `GET/POST /api/clientes`, `GET/PUT/DELETE /api/clientes/{id}`, `GET /api/clientes/buscar`, `GET /api/clientes/documento/{documento}` |
| Notas | `GET/POST /api/notas` (`?ventaId=` filtra por venta), `GET /api/notas/{id}`, `GET /api/notas/motivos`, `GET /api/notas/{id}/sunat`, `POST /api/notas/{id}/sunat/reenviar` |
| Cobranzas | `GET /api/cobranzas` (`?todas=true` incluye pagadas), `GET /api/cobranzas/resumen`, `GET /api/cobranzas/venta/{ventaId}`, `POST /api/cobranzas` |
| Inventario | `GET /api/inventario`, `GET /api/inventario/{productoId}/kardex`, `GET /api/inventario/motivos`, `GET /api/inventario/compras`, `POST /api/inventario/movimientos` (`operacion`: `ENTRADA`, `SALIDA` o `AJUSTE` con el conteo físico) |
| Guías | `GET/POST /api/guias` (`?ventaId=` filtra por venta), `GET /api/guias/{id}`, `GET /api/guias/motivos`, `GET /api/guias/{id}/sunat`, `POST /api/guias/{id}/sunat/reenviar` |
| Productos | `GET/POST /api/productos`, `PUT /api/productos/{id}`, `PATCH /api/productos/{id}/estado`, `GET /api/productos/unidades` |
| Ventas | `GET/POST /api/ventas`, `GET /api/ventas/{id}`, `PATCH /api/ventas/{id}/anular`, `POST /api/ventas/{id}/reintentar-baja`, `GET /api/ventas/cliente/{id}`, `GET /api/ventas/periodo`, `GET /api/ventas/igv-periodo`, `GET /api/ventas/siguiente-numero`, `GET /api/ventas/reportes/por-comprobante`, `GET /api/ventas/reportes/ticket-promedio` |
| Facturación electrónica | `GET /api/ventas/{id}/sunat`, `POST /api/ventas/{id}/sunat/reenviar`, `GET /api/facturacion/estado` |
| Proveedores | `GET/POST /api/proveedores`, `GET/PUT/DELETE /api/proveedores/{id}` |
| Compras | `GET/POST /api/compras`, `GET/PUT/DELETE /api/compras/{id}`, `GET /api/compras/proveedor/{id}`, `GET /api/compras/periodo`, `GET /api/compras/igv-periodo` |
| Tributario | `GET /api/tributario/resumen`, `GET /api/tributario/resumen-mensual`, `GET /api/tributario/calcular`, `GET /api/tributario/configuracion`, `PUT /api/tributario/configuracion/{codigo}` |
| Consultas | `GET /api/consultas/documento/{dni o ruc}` |
| Usuarios | `GET/POST /api/usuarios`, `PATCH /api/usuarios/{id}/estado`, `PATCH /api/usuarios/{id}/trabajador`, `PUT /api/usuarios/{id}/clave` (restablecer) |
| Panel | `GET /api/dashboard` |
| Tareas | `GET/POST /api/tareas`, `PUT /api/tareas/{id}`, `PATCH /api/tareas/{id}/cancelar`, `GET /api/tareas/asignables` |
| Ausencias | `GET/POST /api/ausencias`, `PATCH /api/ausencias/{id}/resolver`, `PATCH /api/ausencias/{id}/anular`, `GET /api/ausencias/saldo/{trabajadorId}?anio=` |
| Mi espacio | `GET /api/mi/tareas`, `PATCH /api/mi/tareas/{id}/estado`, `GET/POST /api/mi/ausencias`, `PATCH /api/mi/ausencias/{id}/retirar`, `GET /api/mi/vacaciones?anio=`, `GET /api/mi/asistencia/resumen?anio=&mes=` |
| Avisos | `GET /api/notificaciones` |
| Vacaciones y documentos | `GET /api/ausencias/vacaciones` (rol vacacional), `GET /api/ausencias/vacaciones/{trabajadorId}`, `GET /api/ausencias/{id}/documento`, `GET /api/mi/vacaciones`, `GET /api/mi/ausencias/{id}/documento` |
| Verificación facial | `GET/POST /api/mi/rostro`, `GET /api/rostros`, `GET /api/rostros/{trabajadorId}/foto`, `PATCH /api/rostros/{trabajadorId}/resolver`, `GET /api/asistencia/por-verificar`, `PATCH /api/asistencia/marcaciones/{id}/verificar` |
| Despachos | `GET /api/despachos`, `GET /api/despachos/{ventaId}` |
| Bitácora | `GET /api/bitacora?desde=&hasta=&usuario=&limite=` |
| Reportes de ventas | `GET /api/ventas/reportes/por-vendedor`, `GET /api/ventas/reportes/por-producto` (`?desde=&hasta=`), `GET /api/ventas/por-despachar` |
| Contraseña olvidada | `POST /api/auth/olvide-clave` (público), `GET /api/usuarios/solicitudes-clave` |

Ejemplo:

```bash
curl -u admin:TU_CLAVE http://localhost:8080/api/consultas/documento/20601030013
```

En la raíz hay archivos JSON de ejemplo (`trabajador.json`, `asistencia.json`, `documento.json`) para probar las peticiones `POST`.

### Idempotencia de la emisión

`POST /api/ventas` acepta el header `Idempotency-Key` (máximo 100 caracteres). Si llega la misma clave del mismo usuario con el mismo cuerpo, el backend devuelve la venta ya creada en lugar de duplicarla; si el cuerpo cambió, responde `409`. Las claves se conservan 48 h (configurable) y el correlativo lo asigna siempre el servidor desde `series_comprobante`, nunca el cliente.

```bash
curl -u administracion1:TU_CLAVE -H "Idempotency-Key: venta-2026-0001" \
  -H "Content-Type: application/json" \
  -d @venta.json http://localhost:8080/api/ventas
```

Si SUNAT ya aceptó el comprobante y la venta se anula, la baja se envía en ese momento. Si el proveedor falla, la venta queda anulada y la baja en `ERROR` o `PENDIENTE`; Contabilidad puede reintentarla con `POST /api/ventas/{id}/reintentar-baja` o esperar el reintento automático.

## Tests

```bash
./mvnw test
```

Los tests usan H2 en memoria: no necesitan Neon, ni internet, ni llamar a APISUNAT o Decolecta.

## Estructura

```
src/main/java/desarrolloWeb/backend/
├── config/       Seguridad, inicializadores, facturación y conexión a Neon
├── controller/   Endpoints REST
├── dto/          Datos que entran y salen de la API
├── entity/       Entidades JPA
├── exception/    Errores del negocio y manejador global
├── repository/   Repositorios de Spring Data
├── security/     Respuestas JSON para 401 y 403
├── service/      Lógica del negocio
└── util/         Cálculos de planilla e IGV, validación de documentos, XML UBL
src/main/resources/db/
├── migration/      Esquema (Flyway V1 a V29; V23 parámetros/SIRE, V24 esquema contable, V25 seguridad/datos personales, V26 integridad contable, V27 eventos contables, V28 costo promedio móvil, V29 expiración de inscripción MFA)
└── datos-ejemplo/  Datos del perfil local
```

Las migraciones V24 a V29 preparan el motor contable, la cola durable de eventos, controles de seguridad y el costo promedio móvil de inventario. El motor permite administrar cuentas, diarios y reglas, registrar/reversar asientos balanceados, cerrar/reabrir periodos y consultar libros y estados financieros desde `/api/contabilidad`. Los eventos sin regla quedan pendientes y pueden reintentarse después de configurar el plan contable. No se cargan imputaciones PCGE por defecto; el negocio debe mantener el plan y las reglas de contabilización.

## Contabilidad y seguridad

- El costo de inventario se determina por promedio móvil. Las entradas deben incluir costo unitario; las salidas toman el promedio vigente y actualizan el kardex. El criterio debe aplicarse consistentemente y revisarse con la política contable de la empresa.
- Los pagos desde el umbral vigente `SEGURIDAD_MONTO_DOBLE_APROBACION` pasan por aprobación y ejecución de personas distintas. El parámetro inicial de S/ 5 000 proviene de política interna, no de una tasa legal; Administración debe mantenerlo.
- MFA TOTP está disponible para ADMIN y CONTABILIDAD mediante `/api/auth/mfa/{estado,iniciar,confirmar}`. Después de habilitarlo, el inicio de sesión requiere el código. Configura `JWT_SECRET` con al menos 32 caracteres en producción; la clave de cifrado MFA se deriva de esa configuración. El perfil local habilita la consola H2; los demás perfiles la mantienen desactivada.
- El acceso y refresh token rotan mediante `/api/auth/refresh`; la API almacena hashes de refresh tokens y revoca la familia al detectar reutilización. El frontend reintenta una petición tras renovar la sesión.
- CORS admite únicamente orígenes exactos configurados en `CORS_ORIGENES`; se rechazan comodines. La API agrega HSTS, CSP, `X-Content-Type-Options` y `Referrer-Policy`.
- No se debe interpretar la migración de datos personales como cumplimiento integral de la Ley 29733: están creadas tablas para inventario, flujos transfronterizos, solicitudes ARCO, archivo e historial de claves, pero falta completar sus flujos de servicio, la política de retención por finalidad y el cifrado de datos personales ya persistidos. No registrar información real sensible hasta cerrar esos controles y documentar el proveedor/ubicación de base de datos.
- SIRE y sus fechas se consultan desde parámetros con vigencia. SUNAT indica que desde junio de 2026 los sujetos obligados a llevar RVIE y RCE deben usar SIRE; la R.S. 000075-2026/SUNAT precisa que desde ese mes los nuevos obligados lo usan desde el período en que adquieren la obligación. Los grupos anteriores tuvieron fechas escalonadas; el negocio debe verificar RUC, régimen y fecha de incorporación con el contador antes de activar un bloqueo general de PLE. Fuentes: [cronograma SIRE SUNAT](https://emprender.sunat.gob.pe/comprobantes-libros/registros-libros-electronicos/sistema-integrado-registros-electronicos-sire) y [R.S. 000075-2026/SUNAT](https://www.sunat.gob.pe/legislacion/superin/2026/000075-2026.pdf).
