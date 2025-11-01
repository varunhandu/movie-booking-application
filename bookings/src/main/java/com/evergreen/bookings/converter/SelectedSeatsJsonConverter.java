package com.evergreen.bookings.converter;

import java.io.IOException;
import java.util.List;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = false)
public class SelectedSeatsJsonConverter implements AttributeConverter<List<String>, JsonNode> {
    private static final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public JsonNode convertToDatabaseColumn(List<String> attribute) {
        if (attribute == null) {
            return null;
        }
        try {
            return objectMapper.valueToTree(attribute);
        } catch (IllegalArgumentException e) {
            System.err.println("Error converting List<String> to JSON Node: " + e.getMessage());
            throw new RuntimeException("Error converting List<String> to JSON Node", e);
        }
    }

    @Override
    public List<String> convertToEntityAttribute(JsonNode dbData) {
        if (dbData == null) {
            return null;
        }
        try {
            return objectMapper.readValue(objectMapper.treeAsTokens(dbData), new TypeReference<List<String>>(){});
        } catch (IOException e) {
            System.err.println("Error converting JSON Node to List<String>: " + e.getMessage());
            throw new RuntimeException("Error converting JSON Node to List<String>", e);
        }
    }
    
}
