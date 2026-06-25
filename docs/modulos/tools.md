# Módulo `tools`

## Resumen

El módulo **tools** implementa la capa de **function calling** de Spring AI. Convierte las operaciones de notas expuestas por el ACL en herramientas (`@Tool`) que el LLM puede invocar de forma autónoma según la intención del usuario.

| Atributo | Valor |
|----------|-------|
| Paquete raíz | `com.sanez.app.tools` |
| Tipo Modulith | Cerrado (dependencias controladas) |
| Depende de | `config`, `acl :: Api` |
| Consumido por | `chat` |

---

## Qué hace

- Define herramientas invocables por el LLM para consultar notas del usuario.
- Recupera el JWT del contexto de herramientas (`ToolContext`) y lo propaga al ACL.
- Traduce la intención del usuario (pregunta en lenguaje natural) en llamadas concretas al dominio de notas.
- Aísla al módulo `chat` de los detalles de cómo se ejecutan las consultas de datos.

---

## Cómo lo hace

### Componente principal: `NotasTools`

`src/main/java/com/sanez/app/tools/NotasTools.java` es un `@Component` que inyecta `NotasAclService` (API pública del ACL) y expone métodos anotados con `@Tool` de Spring AI.

Cada herramienta sigue el mismo patrón:

1. Recibe parámetros de negocio anotados con `@ToolParam` (visibles para el LLM).
2. Recibe `ToolContext` (no visible para el LLM; inyectado por Spring AI).
3. Extrae el JWT: `(String) toolContext.getContext().get("jwt")`.
4. Delega en `NotasAclService`.
5. En caso de error, registra el fallo y devuelve un valor seguro (lista vacía o `null`).

### Herramientas disponibles

| Herramienta | Parámetros | Retorno | Cuándo la usa el LLM |
|-------------|------------|---------|----------------------|
| `buscarNotas` | `keyword` (String) | `List<NotaDto>` | El usuario pregunta por notas sobre un tema |
| `obtenerNotasRecientes` | `limit` (String, default 10, max 50) | `List<NotaDto>` | El usuario pregunta qué anotó recientemente |
| `obtenerNotasPorCategoria` | `categoria` (String) | `List<NotaDto>` | El usuario pregunta por una categoría específica |
| `obtenerEstadisticas` | — | `EstadisticasResponse` | El usuario pregunta cuántas notas tiene o cómo están distribuidas |
| `obtenerNotasFavoritas` | — | `List<NotaDto>` | El usuario pregunta por sus notas favoritas |
| `obtenerTodasLasNotas` | — | `List<NotaDto>` | El usuario pide ver todas sus notas |

Las descripciones de cada `@Tool` guían al LLM sobre cuándo invocar cada herramienta. Por ejemplo:

```java
@Tool(description = """
        Busca notas por palabra clave en título o contenido.
        Úsalo cuando el usuario pregunte por notas sobre un tema específico.
        """)
public List<NotaDto> buscarNotas(
        @ToolParam(description = "Palabra clave a buscar") String keyword,
        ToolContext toolContext
) { ... }
```

### Propagación del JWT

El JWT no viaja como parámetro visible para el LLM. El módulo `chat` lo inyecta en el contexto al invocar el `ChatClient`:

```java
chatClient.prompt()
    .user(request.mensaje())
    .toolContext(Map.of("jwt", jwt))
    ...
```

`NotasTools` lo recupera internamente:

```java
String jwt = (String) toolContext.getContext().get("jwt");
return aclService.buscarNotas(keyword, jwt);
```

Esto evita que el modelo manipule o exponga el token en sus argumentos de herramienta.

### Validación de parámetros

`obtenerNotasRecientes` incluye lógica de saneamiento del parámetro `limit`:

- Si es `null` o vacío → default `10`.
- Si no es numérico → default `10` con log de advertencia.
- Si es numérico → acotado entre `1` y `50`.

### Manejo de errores

Todas las herramientas envuelven la llamada al ACL en `try/catch`:

| Tipo de retorno | Valor en error |
|-----------------|----------------|
| `List<NotaDto>` | `List.of()` (lista vacía) |
| `EstadisticasResponse` | `null` |

El LLM recibe un resultado vacío y, según el system prompt de `chat`, debe responder "No encontré notas con esos criterios" en lugar de inventar datos.

---

## Estructura del módulo

```
com.sanez.app.tools/
├── package-info.java    # allowedDependencies = {"config", "acl :: Api"}
└── NotasTools.java      # Herramientas @Tool para Spring AI
```

---

## Rol en la arquitectura

```mermaid
flowchart LR
    config[config]
    acl["acl :: Api"]
    tools[tools]
    chat[chat]
    llm["Groq API"]

    tools --> config
    tools --> acl
    chat --> tools
    chat -->|"ChatClient + defaultTools"| llm
    llm -->|"tool call"| tools
```

### Flujo de invocación de herramienta

```mermaid
sequenceDiagram
    participant Chat as chat.ChatController
    participant LLM as Groq API
    participant Tools as tools.NotasTools
    participant ACL as acl.NotasAclService

    Chat->>LLM: prompt + toolContext(jwt) + tools registradas
    LLM-->>Chat: decide invocar buscarNotas("trabajo")
    Chat->>Tools: buscarNotas("trabajo", ToolContext{jwt})
    Tools->>ACL: buscarNotas("trabajo", jwt)
    ACL-->>Tools: List NotaDto
    Tools-->>LLM: resultado de la herramienta
    LLM-->>Chat: respuesta en lenguaje natural
```

1. `ChatConfig` registra `NotasTools` como herramientas por defecto del `ChatClient`.
2. El LLM analiza el mensaje del usuario y decide si necesita datos.
3. Si decide invocar una herramienta, Spring AI ejecuta el método `@Tool` correspondiente.
4. `NotasTools` delega en el ACL y devuelve el resultado al LLM.
5. El LLM sintetiza la respuesta final con los datos obtenidos.

---

## Dependencias permitidas

Declaradas en `src/main/java/com/sanez/app/tools/package-info.java`:

```java
@ApplicationModule(
    displayName = "Tools",
    allowedDependencies = {"config", "acl :: Api"}
)
```

| Puede importar | No puede importar |
|----------------|-------------------|
| `com.sanez.app.acl.api.NotasAclService` | `com.sanez.app.acl.notas.NotasAclClient` |
| `com.sanez.app.acl.api.dto.*` | `com.sanez.app.acl.mapper.*` |
| Beans de `config` | Clases de `chat` |

---

## Reglas de mantenimiento

### Añadir una nueva herramienta

1. Añadir el método correspondiente en `NotasAclService` (módulo `acl`).
2. Implementar la llamada HTTP en `NotasAclClient` (módulo `acl`).
3. Crear el método `@Tool` en `NotasTools` que delegue en el servicio ACL.
4. Escribir una descripción clara en `@Tool` y `@ToolParam` para guiar al LLM.
5. Verificar que `ModularityTests` sigue pasando.

### Buenas prácticas

- Mantener las descripciones de `@Tool` en español, alineadas con el system prompt.
- No exponer el JWT como `@ToolParam`; siempre usar `ToolContext`.
- Devolver valores seguros en error para que el LLM no alucine datos.
- No acceder a clases internas del ACL; solo la interfaz `NotasAclService` y sus DTOs.

---

## Extensión prevista

- **Nuevas herramientas de escritura** (crear, editar, borrar notas): requieren nuevos métodos en el ACL y nuevas operaciones HTTP.
- **Herramientas de otros dominios:** crear nuevas clases `@Component` en `tools` consumiendo APIs públicas de otros módulos ACL.
- **Resultados tipados:** introducir un wrapper `ToolResult<T>` para distinguir éxito, vacío y error sin depender de listas vacías o `null`.

---

## Referencias

- [Arquitectura general](../arquitectura.md)
- [Módulo config](config.md)
- [Módulo acl](acl.md)
- [Módulo chat](chat.md)
- [Spring AI — Tool Calling](https://docs.spring.io/spring-ai/reference/api/tools.html)
