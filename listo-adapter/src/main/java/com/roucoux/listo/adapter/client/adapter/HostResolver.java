package com.roucoux.listo.adapter.client.adapter;

import java.net.InetAddress;
import java.net.UnknownHostException;

public interface HostResolver {

    InetAddress[] resolve(String host) throws UnknownHostException;
}
