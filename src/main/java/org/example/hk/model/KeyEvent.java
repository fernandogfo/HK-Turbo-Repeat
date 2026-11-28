package org.example.hk.model;

/**
 * Evento de teclado já normalizado, pronto para o processamento.
 *
 * @param vk        código virtual normalizado (modificadores esquerda/direita viram o código genérico)
 * @param scanCode  código de varredura usado na injeção
 * @param pressed   true para key down, false para key up
 * @param extended  true para teclas estendidas (setas, Insert, Delete, etc.)
 * @param injected  true quando o evento veio do próprio programa
 * @param timestamp timestamp monotônico de captura
 */
public record KeyEvent(
        int vk,
        int scanCode,
        boolean pressed,
        boolean extended,
        boolean injected,
        long timestamp
) {
}
