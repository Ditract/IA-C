# Módulo `chat`

## Resumen

El módulo **chat** es la capa de **presentación y orquestación conversacional**. Expone la API REST de chat, configura los clientes de Spring AI, gestiona la memoria conversacional y coordina flujos proactivos y contextuales usando datos del ACL.

| Atributo | Valor |
|----------|-------|
| Paquete raíz | `com.sanez.app.chat` |
| Tipo Modulith | Cerrado (dependencias controladas) |
| Depende de | `config`, `tools`, `acl :: Api` |
| Puerto | `8081` (configurado en `application.properties`) |
| Proveedor LLM | Groq (API compatible OpenAI) |

---

## Qué hace

- Recibe peticiones HTTP del frontend Angular y las traduce en interacciones con el LLM.
- Extrae el JWT del header `Authorization` y lo propaga al contexto de herramientas.
- Administra sesiones de chat mediante `sessionId` y memoria conversacional.
- Genera mensajes proactivos de bienvenida con datos reales del usuario.
- Genera mensajes contextuales tras acciones CRUD en la aplicación de notas.
- Ofrece respuestas síncronas y en streaming (SSE).

---

## Cómo lo hace

### Componentes principales

| Componente | Archivo | Responsabilidad |
|------------|---------|-----------------|
| `ChatController` | `chat/ChatController.java` | Endpoints REST, extracción de JWT |
| `ChatConfig` | `chat/ChatConfig.java` | Beans de `ChatClient`, memoria, system prompts |
| `ProactiveInsightService` | `chat/ProactiveInsightService.java` | Mensaje de bienvenida con datos del ACL |
| `ContextualInsightService` | `chat/ContextualInsightService.java` | Mensajes tras acciones CRUD |
| `ProactiveInsightContext` | `chat/ProactiveInsightContext.java` | Construcción de contexto para bienvenida |

### Endpoints REST

| Método | Ruta | Descripción |
|--------|------|-------------|
| `POST` | `/api/chat` | Chat síncrono; devuelve `ChatResponse` completo |
| `POST` | `/api/chat/stream` | Chat en streaming (`text/event-stream`) |
| `GET` | `/api/chat/bienvenida` | Mensaje proactivo al abrir el chat |
| `POST` | `/api/chat/contextual` | Mensaje contextual tras una acción CRUD |

Todos los endpoints requieren el header `Authorization: Bearer <jwt>` para acceder a datos del usuario.

### DTOs

| DTO | Campos | Uso |
|-----|--------|-----|
| `ChatRequest` | `mensaje`, `sessionId` (opcional) | Entrada de chat síncrono y streaming |
| `ChatResponse` | `respuesta`, `sessionId` | Salida de todos los flujos |
| `ContextualChatRequest` | `accion`, `notaId`, `tituloNota`, `categoria`, `sessionId` | Entrada del flujo contextual |

### Configuración de clientes IA: `ChatConfig`

`ChatConfig` define tres beans de `ChatClient` con system prompts especializados:

| Bean | Propósito | Tools | Memoria |
|------|-----------|-------|---------|
| `asistenteNotas` | Chat principal con function calling | `NotasTools` (por defecto) | `MessageWindowChatMemory` |
| `asistenteProactivo` | Mensaje de bienvenida | Ninguna | No usa memoria en el prompt |
| `asistenteContextual` | Reacción a acciones CRUD | Ninguna | Escribe en memoria tras generar |

El `asistenteNotas` incluye reglas clave en su system prompt:

- **Alcance estricto:** solo notas personales del usuario. Preguntas off-topic (matemáticas, programación, noticias, etc.) se rechazan con: *"Solo puedo ayudarte con tus notas. ¿Qué te gustaría buscar o revisar?"*
- **Tono:** español, cercano y profesional; respuestas útiles, no monosílabos.
- **Herramientas:** invocar siempre la tool para cantidades; citar números exactos; no reutilizar cifras sin re-verificar.
- **Formato listados:** si devuelve 2+ notas, tabla Markdown GFM con columnas `Título | Categoría | Fecha` (máx. 15 filas).
- **Formato 1 nota:** título en negrita + categoría + resumen breve.
- **Sin datos:** "No encontré notas con esos criterios".
- **Errores de tool:** una disculpa breve + alternativa; no repetir el mismo mensaje de error.
- No inventar información que no esté en las notas.

El `asistenteProactivo` (bienvenida) genera 3–4 frases con insights concretos (totales, categoría dominante, highlight reciente), permite Markdown ligero y mantiene el alcance solo-notas.

El `asistenteContextual` (CRUD) responde de forma natural y accionable en 1–2 frases, sin tablas, con sugerencias según la acción (`CREAR`, `EDITAR`, `BORRAR`, `FAVORITA`).

El frontend Angular renderiza las tablas Markdown del asistente con estilos dedicados (panel ~520px, pills de categoría).

### Extracción y propagación del JWT

`ChatController.extractJwt()` lee el header `Authorization`:

```java
if (authHeader != null && authHeader.startsWith("Bearer ")) {
    return authHeader.substring(7);
}
return "";
```

En el chat principal, el JWT se inyecta en el contexto de herramientas:

```java
chatClient.prompt()
    .user(request.mensaje())
    .toolContext(Map.of("jwt", jwt))
    .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, sessionId))
    .call()
    .content();
```

### Memoria conversacional

- Bean `ChatMemory` basado en `MessageWindowChatMemory`.
- Cada petición de chat asocia mensajes a un `sessionId` (UUID generado si no se envía).
- Los flujos proactivo y contextual escriben la respuesta del asistente en memoria para continuidad en la conversación.

### Flujo de chat principal

```mermaid
sequenceDiagram
    participant Client as Frontend Angular
    participant Controller as ChatController
    participant LLM as Groq API
    participant Tools as NotasTools
    participant ACL as NotasAclService
    participant Notas as Notas-app

    Client->>Controller: POST /api/chat + Bearer JWT
    Controller->>Controller: extractJwt()
    Controller->>LLM: prompt + toolContext(jwt) + memoria(sessionId)
    LLM-->>Controller: tool call (si necesita datos)
    Controller->>Tools: ejecutar @Tool
    Tools->>ACL: operación con jwt
    ACL->>Notas: HTTP + Bearer JWT
    Notas-->>ACL: datos
    ACL-->>Tools: DTOs
    Tools-->>LLM: resultado
    LLM-->>Controller: respuesta natural
    Controller-->>Client: ChatResponse
```

### Flujo proactivo: bienvenida

`GET /api/chat/bienvenida` ejecuta `ProactiveInsightService.generarBienvenida()`:

1. Valida que el JWT no esté vacío.
2. Consulta el ACL: perfil, estadísticas y 20 notas recientes.
3. Construye un `ProactiveInsightContext` con:
   - Nombre del usuario.
   - Totales de notas y favoritas.
   - Notas de los últimos 7 días.
   - Notas sin categoría.
   - Categoría dominante.
   - Highlights de las 5 notas más recientes.
   - Alertas (sin notas, sin favoritas, inactividad, concentración en una categoría).
4. Envía el contexto al `asistenteProactivo` para generar un mensaje breve.
5. Guarda la respuesta en memoria y devuelve `ChatResponse`.

### Flujo contextual: acciones CRUD

`POST /api/chat/contextual` ejecuta `ContextualInsightService.generarMensajeContextual()`:

1. Valida JWT y acción (`CREAR`, `EDITAR`, `BORRAR`, `FAVORITA`).
2. Resuelve contexto de la nota:
   - Si hay `notaId`, consulta `aclService.obtenerNotaPorId()`.
   - Si no encuentra la nota, usa `tituloNota` y `categoria` del request.
   - Para `FAVORITA`, añade el total de favoritas desde estadísticas.
3. Envía acción + contexto al `asistenteContextual`.
4. Guarda la respuesta en memoria y devuelve `ChatResponse`.

### Streaming SSE

`POST /api/chat/stream` devuelve tokens en tiempo real:

- Usa `.stream().content()` del `ChatClient`.
- Filtra tokens vacíos.
- Corrige espacios iniciales (workaround para Spring AI issue #1089).
- En error, emite un mensaje de fallback en el stream.

---

## Estructura del módulo

```
com.sanez.app.chat/
├── package-info.java              # allowedDependencies = {"config", "tools", "acl :: Api"}
├── ChatController.java            # Endpoints REST
├── ChatConfig.java                # ChatClients y memoria
├── ProactiveInsightService.java   # Flujo de bienvenida
├── ProactiveInsightContext.java   # Contexto para bienvenida
├── ContextualInsightService.java  # Flujo contextual
└── dto/
    ├── ChatRequest.java
    ├── ChatResponse.java
    └── ContextualChatRequest.java
```

---

## Rol en la arquitectura

```mermaid
flowchart TB
    frontend["Frontend Angular :4200"]
    chat["chat"]
    tools[tools]
    acl["acl :: Api"]
    config[config]
    groq["Groq API"]

    frontend -->|"REST + JWT"| chat
    chat --> tools
    chat --> acl
    chat --> config
    chat -->|"Spring AI"| groq
    tools --> acl
```

El módulo `chat` es el **punto de entrada** de la aplicación. Orquesta la interacción entre el usuario, el LLM y los datos de notas, pero no realiza llamadas HTTP directas a Notas-app ni define herramientas IA.

---

## Dependencias permitidas

Declaradas en `src/main/java/com/sanez/app/chat/package-info.java`:

```java
@ApplicationModule(
    displayName = "Chat",
    allowedDependencies = {"config", "tools", "acl :: Api"}
)
```

| Puede importar | No puede importar |
|----------------|-------------------|
| `com.sanez.app.tools.NotasTools` | `com.sanez.app.acl.notas.NotasAclClient` |
| `com.sanez.app.acl.api.NotasAclService` | `com.sanez.app.acl.mapper.*` |
| Beans de `config` | Implementaciones internas del ACL |

**Nota:** `chat` accede directamente a `acl :: Api` en los servicios proactivo y contextual (para obtener perfil, estadísticas y notas), además de usar `tools` para el chat principal con function calling.

---

## Configuración relevante

Propiedades en `src/main/resources/application.properties`:

| Propiedad | Valor | Efecto |
|-----------|-------|--------|
| `server.port` | `8081` | Puerto del servicio |
| `spring.ai.openai.api-key` | `${GROQ_API_KEY}` | Clave API de Groq |
| `spring.ai.openai.base-url` | `https://api.groq.com/openai/v1` | Endpoint compatible OpenAI |
| `spring.ai.openai.chat.options.model` | `meta-llama/llama-4-scout-17b-16e-instruct` | Modelo LLM |
| `spring.ai.openai.chat.options.temperature` | `0.3` | Temperatura baja para respuestas consistentes |
| `spring.ai.openai.chat.options.max-tokens` | `1024` | Límite de tokens por respuesta |

---

## Reglas de mantenimiento

### Añadir un nuevo endpoint de chat

1. Definir el DTO de entrada/salida en `chat/dto/`.
2. Implementar la lógica en un `@Service` o directamente en `ChatController`.
3. Si necesita datos de notas, consumir `NotasAclService` (no el cliente HTTP).
4. Si necesita function calling, reutilizar `asistenteNotas` o crear un nuevo `ChatClient` en `ChatConfig`.

### Añadir un nuevo flujo proactivo/contextual

1. Crear un servicio que consulte el ACL y construya contexto estructurado.
2. Definir un `ChatClient` especializado con system prompt acorde.
3. Escribir la respuesta en `ChatMemory` para continuidad de sesión.

### Buenas prácticas

- Extraer siempre el JWT en el controller; no confiar en que el LLM lo maneje.
- Manejar errores con mensajes amigables al usuario, no stack traces.
- Mantener los system prompts en `ChatConfig`, no dispersos en servicios.
- No importar clases internas del ACL; usar solo `acl :: Api`.

---

## Extensión prevista

- **WebSocket:** nuevo entry point en un módulo hermano que reutilice `tools` y `acl :: Api`.
- **Múltiples asistentes:** nuevos beans `ChatClient` con prompts y herramientas específicas.
- **Persistencia de memoria:** reemplazar `MessageWindowChatMemory` in-memory por almacenamiento externo (Redis, BD).
- **Autenticación centralizada:** mover `extractJwt()` a un filtro o componente de `config`.

---

## Referencias

- [Arquitectura general](../arquitectura.md)
- [Módulo config](config.md)
- [Módulo acl](acl.md)
- [Módulo tools](tools.md)
- [Spring AI — Chat Client](https://docs.spring.io/spring-ai/reference/api/chatclient.html)
