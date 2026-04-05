package com.trainer.excel_trainer.init;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trainer.excel_trainer.dto.ProblemDto;
import com.trainer.excel_trainer.entity.Problem;
import com.trainer.excel_trainer.repository.ProblemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.util.List;

/**
 * 애플리케이션 시작 시 problems.json을 읽어 DB에 초기 데이터를 적재한다.
 * title 중복 체크로 재시작 시 중복 삽입을 방지한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private static final String PROBLEMS_JSON = "problems.json";

    private final ProblemRepository problemRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        ClassPathResource resource = new ClassPathResource(PROBLEMS_JSON);

        if (!resource.exists()) {
            log.warn("[DataInitializer] {} not found in classpath — skipping seed.", PROBLEMS_JSON);
            return;
        }

        List<ProblemDto> dtos;
        try (InputStream is = resource.getInputStream()) {
            dtos = objectMapper.readValue(is, new TypeReference<>() {});
        }

        int inserted = 0;
        for (ProblemDto dto : dtos) {
            if (problemRepository.existsByTitle(dto.getTitle())) {
                log.debug("[DataInitializer] '{}' already exists — skipped.", dto.getTitle());
                continue;
            }
            problemRepository.save(toEntity(dto));
            inserted++;
        }

        log.info("[DataInitializer] Seed complete — {} inserted, {} already existed.",
                inserted, dtos.size() - inserted);
    }

    private Problem toEntity(ProblemDto dto) throws Exception {
        Problem p = new Problem();
        p.setTitle(dto.getTitle());
        p.setDescription(dto.getDescription());
        // rawData List<Map> → JSON 문자열로 직렬화하여 TEXT 컬럼에 저장
        p.setRawData(objectMapper.writeValueAsString(dto.getRawData()));
        p.setCorrectFormula(dto.getCorrectFormula());
        // answerValue: Integer/Long/String 모두 String으로 통일
        p.setAnswerValue(String.valueOf(dto.getAnswerValue()));
        p.setDifficulty(dto.getDifficulty());
        p.setCategory(dto.getCategory());
        return p;
    }
}
