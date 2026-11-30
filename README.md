# Edge: eureka-server y api-gateway

Dos proyectos Maven independientes (Java 21, Spring Boot 3.5.7, Spring Cloud 2025.0.0). Ninguno usa base de datos.

- `eureka-server` (puerto 8761): registro de servicios. No se registra a si mismo.
- `api-gateway` (puerto 8080): gateway reactivo. Rutas explicitas con `lb://`:
  - `/api/auth/**`, `/api/usuarios/**`, `/api/brigadas/**` -> `ms-usuarios`
  - `/api/reportes/**` -> `ms-reportes`
  - `/api/focos/**` -> `ms-monitoreo`

  Filtro JWT global (HS256, `iss=ms-usuarios`, `exp`): exige token salvo `POST /api/auth/**` y `/actuator/health`; responde 401 JSON.
  Filtro de origen: si `ORIGIN_SECRET` no esta vacio, exige `X-Origin-Verify` con ese valor (comparacion en tiempo constante) salvo `/actuator/health`; si no, 403. La cabecera se elimina antes de reenviar. Reintento solo para GET. El cliente Eureka del gateway solo consulta el registro (no se registra).

## Variables

| Proyecto | Variable | Defecto | Descripcion |
|---|---|---|---|
| ambos | `SERVER_PORT` | 8761 / 8080 | Puerto HTTP |
| eureka-server | `PUBLIC_HOST` | `localhost` | Hostname de la instancia |
| api-gateway | `JWT_SECRET` | (obligatoria, >= 32 bytes) | Secreto HS256 |
| api-gateway | `EUREKA_URL` | `http://localhost:8761/eureka/` | Registro a consultar |
| api-gateway | `EUREKA_ENABLED` | `true` | Activa el cliente Eureka |
| api-gateway | `ORIGIN_SECRET` | vacio (desactivado) | Valor esperado de `X-Origin-Verify` |

## Ejecutar

```bash
cd eureka-server && mvn spring-boot:run
cd api-gateway && JWT_SECRET='<secreto de al menos 32 bytes>' mvn spring-boot:run
```

## Probar

```bash
cd eureka-server && mvn verify
cd api-gateway && mvn verify
```

Los tests no usan red ni Docker. Gateway: sin token 401, login sin token permitido, token vencido o con firma invalida 401, origen ausente o incorrecto 403 con `ORIGIN_SECRET` definido, `/actuator/health` libre. Eureka: health publico sin detalles y API de registro operativa.

## Docker

```bash
docker build -t incendios/eureka-server:local eureka-server
docker build -t incendios/api-gateway:local api-gateway
docker run --rm -p 8761:8761 incendios/eureka-server:local
docker run --rm -p 8080:8080 -e JWT_SECRET='<secreto>' -e EUREKA_URL=http://<host>:8761/eureka/ incendios/api-gateway:local
```

Imagen multi-stage (Maven -> JRE 21 alpine), usuario no root, `HEALTHCHECK` sobre `/actuator/health`. Los tests no se ejecutan en la imagen (`-DskipTests`); corren en CI.

## Pipeline

`.github/workflows/ci-cd.yml` (GitHub Actions):

1. **Build y test:** ejecuta `mvn verify` en ambos proyectos, en cada push a `main` o `develop` y en cada pull request.
2. **Imágenes:** solo en `main`, las construye y publica en Amazon ECR con el SHA del commit y `latest`.
3. **Despliegue:** solo en `main`, `scripts/deploy.sh` las ejecuta mediante SSM en el EC2 de Gateway y Eureka.

Requiere los secretos `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` y `AWS_SESSION_TOKEN`, que se renuevan con cada sesión del Learner Lab. La infraestructura se crea antes, desde el repositorio `incendios-infra`.

## Limitaciones

- El gateway abre una conexion nueva por peticion (`httpclient.pool.type: DISABLED`). Swarm balancea por conexion: con el pool activo, las peticiones seguidas reutilizaban la misma conexion y llegaban siempre a la misma replica. A cambio, cada peticion tarda un poco mas.
- Eureka con un solo nodo y sin autenticacion; la autoproteccion (self-preservation) esta desactivada para expirar instancias caidas rapido en la demo.
- El gateway valida el JWT pero no aplica autorizacion por rol; eso queda en cada microservicio.
- Los tests automaticos solo verifican el filtrado. El enrutamiento se probo aparte, en local y en AWS, con `scripts/e2e.sh` de `incendios-infra`.

## Uso de IA

Codigo y documentacion desarrollados con apoyo de Claude (Anthropic)
