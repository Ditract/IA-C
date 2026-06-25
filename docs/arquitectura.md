# Arquitectura — ACL Application

## Resumen ejecutivo

**ACL Application** es un microservicio que actúa como **Anti-Corruption Layer (ACL)** y **asistente conversacional con IA** sobre el dominio de notas personales. El servicio consume la API REST de **Notas-app**, traduce sus contratos a un modelo de dominio propio y expone capacidades de consulta al LLM mediante *function calling* (Spring AI).

La aplicación se implementa como **monolito modular**: un único despliegue con fronteras de código explícitas y verificadas en tiempo de compilación/test mediante **Spring Modulith**.

| Atributo | Valor |
|----------|-------|
| Puerto | `8081` |
| Backend de notas | `http://localhost:8080` (Notas-app) |
| Proveedor LLM | Groq (modelo Llama 4 Scout vía API compatible OpenAI) |
| Java | 17 |
| Framework | Spring Boot 4.0.6 |

---

## Contexto del sistema

```mermaid
flowchart TB
    subgraph clients [Clientes]
        UI[Frontend Angular<br/>localhost:4200]
    end

    subgraph aclApp [ACL Application :8081]
        chat[chat]
        tools[tools]
        acl[acl]
        config[config]
        chat --> tools
        tools --> acl
        chat --> config
        tools --> config
        acl --> config
    end

    subgraph external [Servicios externos]
        notas[Notas-app :8080]
        groq[Groq API]
    end

    UI -->|"POST /api/chat<br/>Authorization: Bearer JWT"| chat
    acl -->|"REST + JWT"| notas
    chat -->|"Spring AI ChatClient"| groq
    tools -->|"ToolContext jwt"| acl
```

El frontend envía mensajes de chat junto con el JWT del usuario. El módulo **chat** orquesta la conversación con el LLM; el módulo **tools** ejecuta las funciones invocadas por el modelo; el módulo **acl** traduce esas operaciones en llamadas HTTP autenticadas hacia Notas-app.

---

## Principios arquitectónicos

1. **Separación de responsabilidades por módulo.** Cada módulo encapsula un bounded context técnico: presentación conversacional, herramientas IA, integración externa y configuración transversal.

2. **ACL como frontera anti-corrupción.** Los DTOs y el esquema de Notas-app permanecen aislados en el interior del módulo `acl`. El resto de la aplicación solo conoce la API pública (`NotasAclService` y sus DTOs).

3. **Modularidad enforced.** Spring Modulith valida que las dependencias entre módulos respeten un grafo declarado. Las violaciones hacen fallar el test `ModularityTests`.

4. **Propagación de identidad.** El JWT del usuario se extrae en la capa HTTP y se inyecta en el contexto de herramientas (`ToolContext`) para que cada llamada al backend de notas se ejecute en nombre del usuario autenticado.

---

## Estructura modular

Los módulos son **subpaquetes directos** de `com.sanez.app`, convención requerida por Spring Modulith:

```
com.sanez.app/
├── AclApplication.java          @SpringBootApplication @Modulith
├── config/                      Configuración transversal (OPEN)
├── acl/                         Anti-Corruption Layer
│   ├── api/                     API pública (@NamedInterface "Api")
│   │   ├── NotasAclService.java
│   │   ├── NotasAclServiceImpl.java
│   │   └── dto/                 NotaDto, EstadisticasResponse
│   ├── notas/                   Cliente HTTP interno
│   ├── mapper/                  Mapeo NotaResponse → NotaDto
│   └── package-info.java
├── tools/                       Function calling (Spring AI @Tool)
└── chat/                        REST API + ChatClient
    └── dto/                     ChatRequest, ChatResponse
```

### Grafo de dependencias permitidas

```mermaid
flowchart LR
    config[config<br/>OPEN]
    acl[acl]
    tools[tools]
    chat[chat]

    tools -->|"acl :: Api"| acl
    chat --> tools
    acl --> config
    tools --> config
    chat --> config
```

| Módulo | Responsabilidad | Depende de |
|--------|-----------------|------------|
| **config** | CORS, configuración compartida | — (OPEN: visible para todos) |
| **acl** | Integración con Notas-app, mapeo de DTOs | config |
| **tools** | Definición de herramientas para el LLM | config, acl :: Api |
| **chat** | Endpoints REST, memoria conversacional, orquestación IA | config, tools |

Reglas clave:

- **chat** no importa código del módulo **acl** directamente.
- **tools** solo accede a `com.sanez.app.acl.api.*` (servicio y DTOs públicos).
- Tipos internos del ACL (`NotasAclClient`, `NotaResponse`, `NotaMapper`) no son visibles fuera de **acl**.

---

## Descripción por módulo

### config

Módulo **OPEN**: expone beans de infraestructura compartida sin restricciones de acceso entre módulos.

Componentes actuales:

- `CorsConfig` — habilita CORS para `/api/**` desde `http://localhost:4200`.

### acl

Implementa el patrón **Anti-Corruption Layer** frente a Notas-app.

**API pública** (`acl.api`):

- `NotasAclService` — contrato de operaciones de dominio (buscar, listar, estadísticas, favoritas, etc.).
- `NotasAclServiceImpl` — fachada que delega en el cliente HTTP interno.
- `NotaDto`, `EstadisticasResponse` — modelos expuestos al resto de la aplicación.

**Implementación interna**:

- `NotasAclClient` — cliente `RestClient` que consume los endpoints de Notas-app propagando el JWT como `Bearer`.
- `NotaResponse` — DTO crudo alineado con el contrato de Notas-app.
- `NotaMapper` — transformación `NotaResponse` → `NotaDto`.
- `NotasAclConfig` — bean `RestClient` con base URL y timeouts configurables.

Endpoints consumidos de Notas-app:

| Operación ACL | Endpoint Notas-app |
|---------------|-------------------|
| Todas las notas | `GET /api/notas` |
| Búsqueda | `GET /api/notas/buscar?q=` |
| Recientes | `GET /api/notas/recientes?limit=` |
| Por categoría | `GET /api/notas/categoria/{cat}` |
| Estadísticas | `GET /api/notas/estadisticas` |
| Favoritas | `GET /api/notas/favoritas` |

### tools

Capa de **function calling** para Spring AI. Cada método anotado con `@Tool` representa una capacidad que el LLM puede invocar de forma autónoma según la intención del usuario.

Herramientas disponibles:

- `buscarNotas`
- `obtenerNotasRecientes`
- `obtenerNotasPorCategoria`
- `obtenerEstadisticas`
- `obtenerNotasFavoritas`
- `obtenerTodasLasNotas`

Todas reciben el JWT desde `ToolContext` (clave `"jwt"`) y delegan en `NotasAclService`.

### chat

Capa de **presentación y orquestación conversacional**.

Componentes:

- `ChatController` — expone la API REST de chat.
- `ChatConfig` — configura `ChatClient` con system prompt, herramientas (`NotasTools`) y memoria conversacional (`MessageWindowChatMemory`).

Endpoints expuestos:

| Método | Ruta | Descripción |
|--------|------|-------------|
| POST | `/api/chat` | Respuesta síncrona completa |
| POST | `/api/chat/stream` | Respuesta en streaming (`text/event-stream`) |

Contrato de entrada (`ChatRequest`):

```json
{
  "mensaje": "¿Qué notas tengo de trabajo?",
  "sessionId": "uuid-opcional"
}
```

Contrato de salida (`ChatResponse`):

```json
{
  "respuesta": "...",
  "sessionId": "uuid-de-sesion"
}
```

---

## Flujo de una petición de chat

```mermaid
sequenceDiagram
    participant Client as Cliente HTTP
    participant Chat as chat.ChatController
    participant LLM as Groq API
    participant Tools as tools.NotasTools
    participant ACL as acl.NotasAclService
    participant Notas as Notas-app

    Client->>Chat: POST /api/chat + Bearer JWT
    Chat->>Chat: extractJwt()
    Chat->>LLM: prompt + toolContext(jwt)
    LLM-->>Chat: tool call: buscarNotas(...)
    Chat->>Tools: buscarNotas(keyword, ToolContext)
    Tools->>ACL: buscarNotas(keyword, jwt)
    ACL->>Notas: GET /api/notas/buscar + Bearer JWT
    Notas-->>ACL: List NotaResponse
    ACL-->>Tools: List NotaDto
    Tools-->>LLM: resultado herramienta
    LLM-->>Chat: respuesta natural
    Chat-->>Client: ChatResponse
```

1. El cliente envía el mensaje con header `Authorization: Bearer <token>`.
2. `ChatController` extrae el JWT y lo incluye en `ToolContext` para las invocaciones de herramientas.
3. Spring AI negocia con el LLM; si el modelo decide usar una herramienta, se ejecuta el método `@Tool` correspondiente.
4. `NotasTools` delega en la API pública del ACL, que realiza la llamada HTTP autenticada.
5. El LLM sintetiza la respuesta en lenguaje natural y el controller la devuelve al cliente.

---

## Stack tecnológico

| Capa | Tecnología |
|------|------------|
| Runtime | Java 17, Spring Boot 4.0.6 |
| Web | Spring WebMVC |
| IA | Spring AI 2.0.0-RC1 (OpenAI-compatible → Groq) |
| Modularidad | Spring Modulith 2.0.6 |
| HTTP cliente | Spring `RestClient` |
| Build | Maven |

Variables de entorno relevantes:

| Variable / propiedad | Uso |
|---------------------|-----|
| `GROQ_API_KEY` | Clave API para el proveedor LLM |
| `notas-app.base-url` | URL base de Notas-app (default: `http://localhost:8080`) |

---

## Verificación arquitectónica

La modularidad no es solo organizacional: se **valida automáticamente** en el pipeline de tests.

**Test de verificación** — `ModularityTests.verifyModularity()`:

```java
ApplicationModules.of(AclApplication.class).verify();
```

Este test falla si un módulo importa tipos de otro módulo fuera de las dependencias declaradas en `package-info.java`.

**Documentación generada** — `ModularityTests.createModuleDocumentation()` produce artefactos en:

```
target/spring-modulith-docs/
├── all-docs.adoc
├── module-acl.puml
├── module-chat.puml
├── module-tools.puml
├── module-config.puml
└── components.puml
```

Ejecutar `./mvnw test` regenera la documentación estructural a partir del código fuente.

---

## Evolución prevista

La arquitectura modular facilita extensiones sin erosionar las fronteras:

- **Nuevas integraciones**: añadir submódulos o paquetes internos en `acl` sin exponer detalles HTTP al resto del sistema.
- **Nuevas herramientas IA**: ampliar `tools` consumiendo únicamente APIs públicas de otros módulos.
- **Canales adicionales**: reutilizar `tools` y `acl` desde nuevos entry points (WebSocket, CLI) en módulos hermanos de `chat`.
- **Errores tipados**: introducir `ToolResult<T>` en `tools` sin acoplar `chat` al cliente HTTP interno del ACL.

---

## Referencias

- [Spring Modulith — Fundamentals](https://docs.spring.io/spring-modulith/reference/fundamentals.html)
- [Spring AI — Tool Calling](https://docs.spring.io/spring-ai/reference/api/tools.html)
- Documentación generada localmente: `target/spring-modulith-docs/all-docs.adoc`
