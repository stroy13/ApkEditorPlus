package com.gmail.heagoo.httpserver;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Enumeration;
import java.util.Locale;

/** Choose a local IPv4 interface without exposing the server on every interface. */
final class LanAddress {
    private LanAddress() { }

    static String find() throws SocketException {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        String selected = null;
        int bestRank = Integer.MAX_VALUE;
        if (interfaces == null) return null;
        while (interfaces.hasMoreElements()) {
            NetworkInterface iface = interfaces.nextElement();
            try {
                if (!iface.isUp() || iface.isLoopback()) continue;
            } catch (SocketException inaccessible) {
                continue;
            }
            String name = iface.getName().toLowerCase(Locale.ROOT);
            Enumeration<InetAddress> addresses = iface.getInetAddresses();
            while (addresses.hasMoreElements()) {
                InetAddress address = addresses.nextElement();
                if (!(address instanceof Inet4Address) || address.isLoopbackAddress()
                        || !(address.isSiteLocalAddress() || address.isLinkLocalAddress())) continue;
                int interfaceRank = name.startsWith("wlan") || name.startsWith("wifi") || name.startsWith("ap")
                        ? 0 : name.startsWith("eth") ? 1 : 2;
                int rank = (address.isLinkLocalAddress() ? 3 : 0) + interfaceRank;
                if (rank < bestRank) {
                    bestRank = rank;
                    selected = address.getHostAddress();
                }
            }
        }
        return selected;
    }
}
