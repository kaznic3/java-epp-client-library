package kz.kaznic.eppclient.response;

/**
 * Availability result for one object identifier in a check response.
 *
 * @param id checked object identifier
 * @param available whether the registry reports the identifier as available
 * @param reason optional registry explanation for the result
 */
public record Availability(String id, boolean available, String reason) {}
