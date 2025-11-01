package com.evergreen.bookings.converter;

import java.io.IOException;
import java.util.List;

import com.evergreen.bookings.DTO.Seat;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = false)
public class SeatingChartJsonConverter implements AttributeConverter<List<List<Seat>>, JsonNode>{
    private static final ObjectMapper objMapper = new ObjectMapper();
    @Override
    public JsonNode convertToDatabaseColumn(List<List<Seat>> attribute) {
        if (attribute == null) {
            return null;
        }
        try {
            return objMapper.valueToTree(attribute);
        } catch (IllegalArgumentException e) {
            System.err.println("Error converting List<List<Seat>> to JSON Node: " + e.getMessage());
            throw new RuntimeException("Error converting List<List<Seat>> to JSON Node", e);
        }
    }

    @Override
    public List<List<Seat>> convertToEntityAttribute(JsonNode dbData) {
        if (dbData == null) {
            return null;
        }
        try {
            return objMapper.readValue(objMapper.treeAsTokens(dbData), new TypeReference<List<List<Seat>>>(){});
        } catch (IOException e) {
            System.err.println("Error converting JSON Node to List<List<Seat>>: " + e.getMessage());
            throw new RuntimeException("Error converting JSON Node to List<List<Seat>>", e);
        }
    }
    
}
