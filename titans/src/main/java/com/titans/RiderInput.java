package com.titans;

/**
 * Flight keys of the local rider. Written by the client tick handler, read only while the local
 * player is simulating the dragon (vehicle movement is client-authoritative).
 */
public final class RiderInput {
    public static volatile boolean ascend;
    public static volatile boolean descend;

    private RiderInput() {}
}
