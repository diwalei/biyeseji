package org.example.aispingboot.DTO.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 我的测评记录
 */
@Data
public class PsychTestRecordDTO {

    private Long id;
    private String testCode;
    private String testName;
    private Integer totalScore;
    private Integer maxScore;
    private String level;
    private String levelText;
    private Integer riskFlag;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
