# Módulo `config`

## Resumen

El módulo **config** contiene la configuración transversal de infraestructura compartida por toda la aplicación. No implementa lógica de negocio ni integraciones externas; su única responsabilidad es exponer beans de Spring reutilizables que otros módulos pueden consumir sin restricciones.

| Atributo | Valor |
|----------|-------|
| Paquete raíz | `com.sanez.app.config` |
| Tipo Modulith | `OPEN` |
| Depende de | Ningún módulo |
| Consumido por | `acl`, `tools`, `chat` |

---

## Qué hace

- Centraliza configuración de infraestructura que afecta a toda la aplicación.
- Habilita CORS para que el frontend Angular (`http://localhost:4200`) pueda consumir los endpoints REST bajo `/api/**`.
- Sirve como punto de extensión para futura configuración compartida (seguridad, beans comunes, etc.).

---

## Cómo lo hace

### Declaración como módulo OPEN

En `src/main/java/com/sanez/app/config/package-info.java` el módulo se declara con `ApplicationModule.Type.OPEN`:

```java
@ApplicationModule(type = ApplicationModule.Type.OPEN, displayName = "Config")
package com.sanez.app.config;
```

Un módulo **OPEN** en Spring Modulith es visible para todos los demás módulos sin necesidad de declararlo explícitamente en `allowedDependencies`. Esto es apropiado para configuración transversal que no pertenece a un bounded context específico.

### Componente principal: `CorsConfig`

`src/main/java/com/sanez/app/config/CorsConfig.java` implementa `WebMvcConfigurer` y registra la política CORS:

```java
registry.addMapping("/api/**")
        .allowedOrigins("http://localhost:4200")
        .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
        .allowedHeaders("*")
        .allowCredentials(true);
```

| Parámetro | Valor | Efecto |
|---------|-------|--------|
| `addMapping` | `/api/**` | Aplica CORS a todos los endpoints de la API REST |
| `allowedOrigins` | `http://localhost:4200` | Solo el frontend Angular en desarrollo local |
| `allowedMethods` | GET, POST, PUT, DELETE, OPTIONS | Métodos HTTP permitidos en preflight |
| `allowedHeaders` | `*` | Acepta cualquier header, incluido `Authorization` |
| `allowCredentials` | `true` | Permite envío de cookies y headers de autenticación |

Spring Boot detecta automáticamente la clase `@Configuration` y aplica la configuración al arrancar la aplicación.

---

## Estructura del módulo

```
com.sanez.app.config/
├── package-info.java    # Declaración Modulith (OPEN)
└── CorsConfig.java      # Política CORS para /api/**
```

---

## Rol en la arquitectura

```mermaid
flowchart TB
    config["config (OPEN)"]
    acl[acl]
    tools[tools]
    chat[chat]

    acl --> config
    tools --> config
    chat --> config
```

El módulo `config` se sitúa en la base del grafo de dependencias. Los demás módulos pueden importar sus clases sin violar las reglas de Spring Modulith, porque un módulo OPEN no impone restricciones de acceso.

**Importante:** `config` no depende de ningún otro módulo. Si en el futuro se añade configuración que requiera tipos de dominio (por ejemplo, beans que usen `NotaDto`), esa configuración debería moverse al módulo correspondiente, no quedarse aquí.

---

## Relación con el flujo de peticiones

Cuando el frontend Angular envía una petición a `http://localhost:8081/api/chat` con el header `Authorization: Bearer <jwt>`:

1. El navegador realiza un preflight `OPTIONS` si la petición es cross-origin.
2. `CorsConfig` responde permitiendo el origen `http://localhost:4200` y el header `Authorization`.
3. La petición real (`POST`, `GET`, etc.) llega al módulo `chat` sin bloqueo CORS.

Sin esta configuración, el frontend no podría enviar el JWT ni consumir los endpoints de chat.

---

## Reglas de mantenimiento

| Hacer | No hacer |
|-------|----------|
| Añadir configuración transversal reutilizable (CORS, beans de infraestructura) | Colocar lógica de negocio o integraciones HTTP |
| Mantener el módulo pequeño y sin dependencias hacia otros módulos | Importar clases de `acl`, `tools` o `chat` |
| Documentar cada bean nuevo con su propósito y alcance | Exponer DTOs o servicios de dominio desde aquí |

---

## Extensión prevista

Ejemplos de configuración que podrían añadirse en el futuro:

- Filtros de seguridad compartidos.
- Configuración de logging estructurado.
- Beans de `RestClient` genéricos (si no son específicos de un bounded context).

Cualquier configuración específica de un dominio (por ejemplo, el `RestClient` de Notas-app) debe permanecer en el módulo que la consume (`acl`), no en `config`.

---

## Referencias

- [Arquitectura general](../arquitectura.md)
- [Módulo acl](acl.md)
- [Módulo tools](tools.md)
- [Módulo chat](chat.md)
- [Spring Modulith — Open Modules](https://docs.spring.io/spring-modulith/reference/fundamentals.html#modules.open)
