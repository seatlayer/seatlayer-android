package io.seatlayer.android

/* What a controller answers itself, before or instead of the page. */

internal fun requireNonEmptyValue(value: String, name: String) {
    if (value.isBlank()) throw badPickerPayload("$name is required")
}

internal fun requireNonEmptyValues(values: List<String>, name: String) {
    if (values.any(String::isBlank)) {
        throw badPickerPayload("$name must contain non-empty strings")
    }
}

internal fun requirePositiveValue(value: Int, name: String) {
    if (value <= 0) throw badPickerPayload("$name must be a positive integer")
}

internal fun badPickerPayload(message: String): SeatLayerException.Bridge =
    pickerBridgeFailure("bad_payload", "SeatLayer $message.")

internal fun pickerDecodingFailure(message: String): SeatLayerException.Bridge =
    pickerBridgeFailure("decoding", message)

internal fun pickerBridgeFailure(code: String, message: String): SeatLayerException.Bridge =
    SeatLayerException.Bridge(
        BridgeErrorDetails(
            code = code,
            message = message,
            retryable = false,
            conflicts = emptyList(),
            metadata = null,
        ),
    )
