package kz.newt.eppclient;

import java.time.Instant;

/** Metadata of the message currently at the head of the EPP poll queue. */
public record EppPollQueue(long count, String id, Instant queuedAt, String message) {
}
