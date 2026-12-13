package com.bloodwyrm.caraxes.entity.ai;

/** Why a dragon is fighting; changes how hard and how long it fights. */
public enum TargetReason {
    /** It was attacked. */
    SELF_DEFENSE,
    /** Its owner was attacked, or its owner is fighting. */
    DEFEND_OWNER,
    /** A companion dragon was attacked. */
    DEFEND_COMPANION,
    /** A hostile creature that is after it, its owner or companions, or came too close. */
    THREAT,
    /** Another dragon it is fighting over rank or territory. */
    RIVAL,
    /** A player that ignored its warnings. */
    INTRUDER,
    /** Its owner kept hitting it: one warning snap, then it lets go. */
    OWNER_WARNING
}
