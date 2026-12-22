package com.roucoux.listo.infrastructure.live;

import java.io.IOException;

public interface ListChannel {

    void message(String message) throws IOException;

    void ping() throws IOException;

    void close();
}
