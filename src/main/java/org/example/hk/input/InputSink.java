package org.example.hk.input;

/** Abstração para envio de teclas. Permite trocar SendInput por um sink HID no futuro. */
public interface InputSink extends AutoCloseable {
    void sendDown(int scanCode, boolean extended);

    void sendUp(int scanCode, boolean extended);

    @Override
    void close();
}
