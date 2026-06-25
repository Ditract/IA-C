# Módulo `acl`

## Resumen

El módulo **acl** implementa el patrón **Anti-Corruption Layer (ACL)** frente a **Notas-app** (`http://localhost:8080`). Traduce los contratos HTTP externos a un modelo de dominio propio y expone una API pública que el resto de la aplicación consume sin conocer detalles de la integración.

| Atributo | Valor |
|----------|-------|
| Paquete raíz | `com.sanez.app.acl` |
| Tipo Modulith | Cerrado (dependencias controladas) |
| Depende de | `config` |
| Consumido por | `tools` (vía `acl :: Api`), `chat` (vía `acl :: Api`) |
| Backend externo | Notas-app en `notas-app.base-url` |

---

## Qué hace

- Consume la API REST de Notas-app mediante HTTP autenticado con JWT.
- Traduce DTOs externos (`NotaResponse`, `PerfilResponse`) a DTOs propios (`NotaDto`, `PerfilDto`, `EstadisticasResponse`).
- Expone un contrato de servicio estable (`NotasAclService`) para operaciones de notas y perfil.
- Aísla al resto de la aplicación de cambios en el esquema o endpoints de Notas-app.

---

## Cómo lo hace

### Capas internas

```mermaid
flowchart TB
    subgraph publicApi ["API pública (acl :: Api)"]
        service["NotasAclService"]
        impl["NotasAclServiceImpl"]
        dtos["NotaDto, PerfilDto, EstadisticasResponse"]
    end

    subgraph internal ["Implementación interna (no exportada)"]
        client["NotasAclClient"]
        mapper["NotaMapper"]
        rawDtos["NotaResponse, PerfilResponse"]
        httpConfig["NotasAclConfig"]
    end

    subgraph external [Externo]
        notasApp["Notas-app :8080"]
    end

    service --> impl
    impl --> client
    client --> mapper
    client --> rawDtos
    client -->|"RestClient + Bearer JWT"| notasApp
    httpConfig --> client
```

### API pública: `acl :: Api`

Los paquetes `acl.api` y `acl.api.dto` se marcan con `@NamedInterface("Api")` en sus respectivos `package-info.java`. Solo estos tipos son accesibles desde otros módulos:

| Tipo | Ubicación | Descripción |
|------|-----------|-------------|
| `NotasAclService` | `acl/api/NotasAclService.java` | Contrato de operaciones de dominio |
| `NotasAclServiceImpl` | `acl/api/NotasAclServiceImpl.java` | Implementación que delega en el cliente HTTP |
| `NotaDto` | `acl/api/dto/NotaDto.java` | Nota en el modelo propio |
| `PerfilDto` | `acl/api/dto/PerfilDto.java` | Perfil del usuario |
| `EstadisticasResponse` | `acl/api/dto/EstadisticasResponse.java` | Estadísticas agregadas de notas |

### Contrato `NotasAclService`

Todas las operaciones reciben el JWT del usuario como parámetro explícito:

| Método | Descripción |
|--------|-------------|
| `obtenerTodasLasNotas(jwt)` | Lista completa de notas del usuario |
| `buscarNotas(keyword, jwt)` | Búsqueda por palabra clave en título o contenido |
| `obtenerNotasRecientes(limit, jwt)` | Notas más recientes con límite configurable |
| `obtenerNotasPorCategoria(categoria, jwt)` | Filtro por categoría (TRABAJO, PERSONAL, etc.) |
| `obtenerEstadisticas(jwt)` | Totales, favoritas, desglose por categoría, fechas |
| `obtenerNotasFavoritas(jwt)` | Notas marcadas como favoritas |
| `obtenerPerfil(jwt)` | Nombre y favoritas del perfil del usuario |
| `obtenerNotaPorId(id, jwt)` | Búsqueda de una nota por ID (filtra desde el listado completo) |

### Cliente HTTP: `NotasAclClient`

`src/main/java/com/sanez/app/acl/notas/NotasAclClient.java` es el componente interno que realiza las llamadas HTTP. Para cada operación:

1. Construye la URI del endpoint de Notas-app.
2. Añade el header `Authorization: Bearer <jwt>`.
3. Deserializa la respuesta a DTOs crudos (`NotaResponse`, `PerfilResponse`).
4. Mapea el resultado a DTOs públicos mediante `NotaMapper`.

| Operación ACL | Endpoint Notas-app |
|---------------|-------------------|
| Todas las notas | `GET /api/notas` |
| Búsqueda | `GET /api/notas/buscar?q={keyword}` |
| Recientes | `GET /api/notas/recientes?limit={limit}` |
| Por categoría | `GET /api/notas/categoria/{categoria}` |
| Estadísticas | `GET /api/notas/estadisticas` |
| Favoritas | `GET /api/notas/favoritas` |
| Perfil | `GET /api/perfiles/mi-perfil` |

### Configuración HTTP: `NotasAclConfig`

`src/main/java/com/sanez/app/acl/notas/NotasAclConfig.java` crea el bean `RestClient` con:

- **Base URL:** propiedad `notas-app.base-url` (default: `http://localhost:8080`).
- **Connect timeout:** 5 segundos.
- **Read timeout:** 10 segundos.

### Mapeo: `NotaMapper`

`src/main/java/com/sanez/app/acl/mapper/NotaMapper.java` traduce `NotaResponse` → `NotaDto`:

```
NotaResponse (externo)          NotaDto (público)
├── id                    →     id
├── titulo                →     titulo
├── contenido             →     contenido
├── categoria             →     categoria
├── createdAt             →     createdAt
└── updatedAt             →     updatedAt
```

Los tipos `NotaResponse` y `PerfilResponse` permanecen encapsulados dentro de `acl.notas.dto` y no son visibles fuera del módulo.

---

## Estructura del módulo

```
com.sanez.app.acl/
├── package-info.java              # allowedDependencies = "config"
├── api/                           # @NamedInterface("Api") — API pública
│   ├── package-info.java
│   ├── NotasAclService.java
│   ├── NotasAclServiceImpl.java
│   └── dto/
│       ├── package-info.java
│       ├── NotaDto.java
│       ├── PerfilDto.java
│       └── EstadisticasResponse.java
├── notas/                         # Cliente HTTP (interno)
│   ├── NotasAclClient.java
│   ├── NotasAclConfig.java
│   └── dto/
│       ├── NotaResponse.java
│       └── PerfilResponse.java
└── mapper/
    └── NotaMapper.java
```

---

## Propagación del JWT

El ACL no extrae el JWT de la petición HTTP. Recibe el token como parámetro `String jwt` en cada método del servicio. La responsabilidad de extraerlo recae en los módulos consumidores:

- **chat:** extrae el JWT del header `Authorization` en `ChatController`.
- **tools:** lo obtiene de `ToolContext.getContext().get("jwt")`, inyectado por `chat`.

El cliente HTTP propaga el token así:

```java
.headers(h -> h.setBearerAuth(jwt))
```

---

## Rol en la arquitectura

```mermaid
flowchart LR
    config[config]
    acl["acl"]
    tools[tools]
    chat[chat]
    notasApp["Notas-app"]

    acl --> config
    tools -->|"acl :: Api"| acl
    chat -->|"acl :: Api"| acl
    acl -->|"REST + JWT"| notasApp
```

### Flujo típico (invocado desde tools)

```mermaid
sequenceDiagram
    participant Tools as tools.NotasTools
    participant ACL as acl.NotasAclService
    participant Client as acl.NotasAclClient
    participant Mapper as acl.NotaMapper
    participant Notas as Notas-app

    Tools->>ACL: buscarNotas(keyword, jwt)
    ACL->>Client: buscarNotas(keyword, jwt)
    Client->>Notas: GET /api/notas/buscar?q=keyword + Bearer JWT
    Notas-->>Client: List NotaResponse
    Client->>Mapper: toDtoList(responses)
    Mapper-->>Client: List NotaDto
    Client-->>ACL: List NotaDto
    ACL-->>Tools: List NotaDto
```

---

## Reglas de frontera (Spring Modulith)

| Permitido | Prohibido |
|-----------|-----------|
| Otros módulos importan `com.sanez.app.acl.api.*` | Importar `acl.notas.*`, `acl.mapper.*` desde fuera |
| `acl` depende solo de `config` | `acl` importa tipos de `tools` o `chat` |
| Cambios en Notas-app se absorben aquí | Exponer `NotaResponse` o `NotasAclClient` como API pública |

El test `ModularityTests.verifyModularity()` falla si se viola alguna de estas reglas.

---

## Reglas de mantenimiento

- **Nuevos endpoints de Notas-app:** añadir método en `NotasAclClient`, mapear si es necesario, exponer en `NotasAclService`.
- **Cambio de contrato externo:** modificar solo DTOs internos (`NotaResponse`) y `NotaMapper`; la API pública permanece estable.
- **Nueva integración externa:** crear un subpaquete interno (por ejemplo, `acl.otro-servicio/`) sin exponer detalles HTTP al resto del sistema.

---

## Referencias

- [Arquitectura general](../arquitectura.md)
- [Módulo config](config.md)
- [Módulo tools](tools.md)
- [Módulo chat](chat.md)
- Configuración: `src/main/resources/application.properties` (`notas-app.base-url`)
