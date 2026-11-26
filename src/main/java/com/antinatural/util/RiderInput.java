package com.antinatural.util;

/**
 * Flight keys of the local rider. Written by the client tick handler, read only while the local
 * player is simulating the mount (vehicle movement is client-authoritative), so it is never used
 * for server logic.
 */
public final class RiderInput {
    public static volatile boolean ascend;
    public static volatile boolean descend;

    private RiderInput() {}
}
