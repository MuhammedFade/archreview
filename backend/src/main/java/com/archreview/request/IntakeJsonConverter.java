package com.archreview.request;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import tools.jackson.databind.json.JsonMapper;

/** Stores the intake as one JSON document in a jsonb column. */
@Converter
public class IntakeJsonConverter implements AttributeConverter<Intake, String> {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Override
    public String convertToDatabaseColumn(Intake intake) {
        return intake == null ? null : JSON.writeValueAsString(intake);
    }

    @Override
    public Intake convertToEntityAttribute(String json) {
        return json == null || json.isBlank() ? null : JSON.readValue(json, Intake.class);
    }
}
