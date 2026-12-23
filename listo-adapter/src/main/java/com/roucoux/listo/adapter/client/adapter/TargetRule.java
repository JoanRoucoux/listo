package com.roucoux.listo.adapter.client.adapter;

import java.net.InetAddress;

public interface TargetRule {

    boolean allowsPort(String scheme, int port);

    boolean allows(InetAddress address);
}
