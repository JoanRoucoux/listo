package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.port.in.GreetUseCase;

public class GreetingService implements GreetUseCase {

    @Override
    public String greet(String name) {
        return "hello " + name;
    }
}
