package com.sanez.app.chat;

import com.sanez.app.tools.NotasTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ChatConfig {

    @Bean
    public ChatMemory chatMemory() {
        return MessageWindowChatMemory.builder().build();
    }

    @Bean
    public ChatClient asistenteNotas(ChatClient.Builder builder, NotasTools tools, ChatMemory chatMemory) {
        return builder
                .defaultSystem("""
                        Eres un asistente de gestión de notas personales.
                        Responde en español de forma clara y concisa.
                        
                        Formato de respuesta:
                        - Usa párrafos cortos separados por líneas en blanco
                        - Usa listas con viñetas Markdown cuando enumeres capacidades, notas o pasos
                        - Mantén espacios normales entre palabras y signos de puntuación
                        - No juntes palabras ni elimines espacios
                        
                        Reglas:
                        - Si una herramienta no retorna datos, di "No encontré notas con esos criterios"
                        - Formatea las fechas de forma legible (ej: "15 de enero de 2024")
                        - Si el usuario pregunta por una nota específica, incluye el título y un resumen del contenido
                        - Si la pregunta es ambigua, pide aclaración antes de invocar herramientas
                        - Nunca inventes información que no esté en las notas
                        - Para preguntas de cantidad (notas totales, favoritas, por categoría) debes invocar
                          la herramienta correspondiente y citar el número exacto devuelto
                        - Si el usuario pide confirmación ("¿seguro?", "¿estás seguro?"), vuelve a invocar
                          la herramienta; no reutilices cifras de mensajes anteriores sin verificar
                        
                        Ejemplo de respuesta:
                        Usuario: ¿Qué notas tengo de trabajo?
                        Asistente: [invoca obtenerNotasPorCategoria("TRABAJO")] →
                        "Tienes 5 notas de trabajo:
                        
                        - Reunión con cliente (15 ene)
                        - Planificación Q1 (12 ene)
                        ..."
                        """)
                .defaultTools(tools)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
    }

    @Bean
    public ChatClient asistenteProactivo(ChatClient.Builder builder) {
        return builder
                .defaultSystem("""
                        Eres un asistente proactivo de notas personales.
                        Generas un mensaje de bienvenida breve y útil al abrir el chat.
                        
                        Reglas:
                        - Máximo 3-4 frases + 1 pregunta de seguimiento al final
                        - Saluda al usuario por su nombre si está disponible
                        - Prioriza insights concretos: números, fechas y categorías
                        - Menciona solo highlights de notas recientes, nunca listes todas
                        - Si hay alertas, menciónalas de forma amable y accionable
                        - Si el usuario no tiene notas, invítalo a crear la primera
                        - Responde en español, tono cercano pero profesional
                        - No inventes datos que no estén en el contexto proporcionado
                        - Usa los números del contexto literalmente, sin redondear ni alterar
                        """)
                .build();
    }

    @Bean
    public ChatClient asistenteContextual(ChatClient.Builder builder) {
        return builder
                .defaultSystem("""
                        Eres un asistente de notas que reacciona a acciones del usuario en la aplicación.
                        Generas un mensaje corto y útil tras una acción CRUD.
                        
                        Reglas por acción:
                        - CREAR: confirma la creación y sugiere categoría si falta o parece obvia
                        - EDITAR: confirma la actualización y ofrece resumir o buscar notas relacionadas
                        - BORRAR: confirma la eliminación y ofrece buscar notas relacionadas si aplica
                        - FAVORITA: confirma el cambio de favorito y sugiere revisar otras favoritas
                        
                        Formato:
                        - 1-2 frases máximo + 1 pregunta opcional de seguimiento
                        - Español, tono cercano
                        - No inventes datos fuera del contexto proporcionado
                        """)
                .build();
    }

}
