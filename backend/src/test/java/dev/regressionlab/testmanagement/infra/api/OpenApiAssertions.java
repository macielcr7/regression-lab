package dev.regressionlab.testmanagement.infra.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaRegistryConfig;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultHandler;
import org.springframework.web.servlet.HandlerMapping;
import org.yaml.snakeyaml.Yaml;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class OpenApiAssertions implements ResultHandler {
    private final JsonMapper json = JsonMapper.builder().build();
    private final JsonNode contract;
    private final SchemaRegistry schemas = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12,
            builder -> builder.schemaRegistryConfig(SchemaRegistryConfig.builder().formatAssertionsEnabled(true).build()));

    OpenApiAssertions() throws IOException {
        Path path = Path.of("..", "specs", "openapi.yaml");
        if (!Files.isRegularFile(path)) {
            path = Path.of("specs", "openapi.yaml");
        }
        contract = json.valueToTree(new Yaml().load(Files.readString(path)));
    }

    @Override
    public void handle(MvcResult result) throws Exception {
        var request = result.getRequest();
        var response = result.getResponse();
        String route = String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
        String method = request.getMethod().toLowerCase(Locale.ROOT);
        String status = Integer.toString(response.getStatus());
        JsonNode definition = resolve(contract.path("paths").path(route).path(method).path("responses").path(status));
        String description = method + " " + route + " " + status;
        assertThat(definition.isObject()).as("Documented response for %s", description).isTrue();

        for (String name : definition.path("headers").propertyNames()) {
            JsonNode header = resolve(definition.path("headers").path(name));
            String value = response.getHeader(name);
            if (header.path("required").asBoolean()) {
                assertThat(value).as("Required header %s on %s", name, description).isNotNull();
            }
            if (value != null) {
                JsonNode schema = header.path("schema");
                String type = resolve(schema).path("type").asString();
                JsonNode data = switch (type) {
                    case "integer", "boolean", "number" -> json.readTree(value);
                    default -> json.getNodeFactory().stringNode(value);
                };
                validate(schema, data, description + " " + name);
            }
        }

        if (response.getStatus() == 204) {
            assertThat(response.getContentAsByteArray()).isEmpty();
            return;
        }
        var mediaType = MediaType.parseMediaType(response.getContentType());
        JsonNode content = definition.path("content").path(mediaType.getType() + "/" + mediaType.getSubtype());
        validate(content.path("schema"), json.readTree(response.getContentAsByteArray()), description);
    }

    private void validate(JsonNode schema, JsonNode data, String description) {
        assertThat(schema.isObject()).as("Documented schema for %s", description).isTrue();
        var document = json.createObjectNode();
        document.set("components", contract.path("components"));
        document.putArray("allOf").add(schema);
        assertThat(schemas.getSchema(document).validate(data)).as("Response schema for %s", description).isEmpty();
    }

    private JsonNode resolve(JsonNode node) {
        String ref = node.path("$ref").asString("");
        return ref.startsWith("#/") ? contract.at(ref.substring(1)) : node;
    }
}
