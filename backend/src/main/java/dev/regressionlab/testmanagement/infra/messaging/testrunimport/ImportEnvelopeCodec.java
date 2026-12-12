package dev.regressionlab.testmanagement.infra.messaging.testrunimport;

import com.fasterxml.jackson.annotation.JsonInclude;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportEvent;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;

public final class ImportEnvelopeCodec {
    private static final int SCHEMA_VERSION = 1;
    private static final int MAX_ENVELOPE_BYTES = 1024;
    private final ObjectMapper json;
    private final ObjectReader reader;

    public ImportEnvelopeCodec(ObjectMapper json) {
        this.json = json;
        this.reader = json.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .with(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY);
    }

    public Message encode(ImportEvent event, int schemaVersion) {
        byte[] body = json.writeValueAsBytes(new Envelope(event.id(), schemaVersion, event.type(), event.importId(),
                event.processingAttempt(), event.failureCode()));
        return MessageBuilder.withBody(body)
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setMessageId(event.id().toString())
                .setTimestamp(Date.from(event.availableAt()))
                .build();
    }

    public Optional<ImportEvent> decodeProcess(Message message) {
        if (message.getBody().length > MAX_ENVELOPE_BYTES) {
            return Optional.empty();
        }
        try {
            JsonNode envelope = reader.readTree(message.getBody());
            JsonNode attempt = envelope.path("processingAttempt");
            JsonNode version = envelope.path("schemaVersion");
            if (!envelope.isObject() || envelope.size() != 5 || !version.isIntegralNumber()
                    || !version.canConvertToInt() || version.intValue() != SCHEMA_VERSION
                    || !ImportEvent.Type.PROCESS.name().equals(envelope.path("type").stringValue())
                    || !attempt.isIntegralNumber() || !attempt.canConvertToInt()
                    || attempt.intValue() < 1 || attempt.intValue() > 4) {
                return Optional.empty();
            }
            UUID eventId = readUuid(envelope.path("eventId"));
            UUID importId = readUuid(envelope.path("importId"));
            Date timestamp = message.getMessageProperties().getTimestamp();
            return Optional.of(new ImportEvent(eventId, importId, attempt.intValue(), ImportEvent.Type.PROCESS,
                    timestamp == null ? Instant.EPOCH : timestamp.toInstant(), null));
        } catch (JacksonException | IllegalArgumentException error) {
            return Optional.empty();
        }
    }

    private static UUID readUuid(JsonNode value) {
        if (!value.isString()) {
            throw new IllegalArgumentException("Expected a UUID string.");
        }
        String text = value.stringValue();
        UUID uuid = UUID.fromString(text);
        if (!uuid.toString().equalsIgnoreCase(text)) {
            throw new IllegalArgumentException("Expected a canonical UUID.");
        }
        return uuid;
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record Envelope(UUID eventId, int schemaVersion, ImportEvent.Type type, UUID importId,
                            int processingAttempt, String failureCode) {
    }
}
