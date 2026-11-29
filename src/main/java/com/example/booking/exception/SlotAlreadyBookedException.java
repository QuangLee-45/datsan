package com.example.booking.exception;

public class SlotAlreadyBookedException extends RuntimeException {

    public SlotAlreadyBookedException(String msg) {
        super(msg);
    }
}
