package com.trainer.excel_trainer.entity.converter;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.List;
import java.util.Map;

/**
 * Problem.rawData 전용 JPA 컨버터.
 *
 * DB 컬럼(TEXT/JSON 문자열) ↔ Java List<Map<String, Object>> 자동 변환.
 * 이전에는 ProblemController와 ExcelScoringService에서 각자
 * objectMapper.readValue()를 호출했지만, 이 컨버터가 그 역할을 대신한다.
 */
@Converter
public class CellDataConverter
        implements AttributeConverter<List<Map<String, Object>>, String> {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<Map<String, Object>>> TYPE_REF =
            new TypeReference<>() {};

    @Override
    public String convertToDatabaseColumn(List<Map<String, Object>> attribute) {
        if (attribute == null) return null;
        try {
            return MAPPER.writeValueAsString(attribute);
        } catch (Exception e) {
            throw new IllegalStateException("rawData 직렬화 실패", e);
        }
    }

    @Override
    public List<Map<String, Object>> convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) return List.of();
        try {
            return MAPPER.readValue(dbData, TYPE_REF);
        } catch (Exception e) {
            throw new IllegalStateException("rawData 역직렬화 실패: " + dbData, e);
        }
    }
}
