
package com.krikbuzz.krikbuzz_live.match.entity;

public enum DeliveryType {

    NORMAL,

    WIDE,

    NO_BALL,

    BYE,

    LEG_BYE;

    public boolean isLegalDelivery() {
        return this != WIDE && this != NO_BALL;
    }
}
