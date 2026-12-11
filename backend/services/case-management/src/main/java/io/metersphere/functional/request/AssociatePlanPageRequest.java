package io.metersphere.functional.request;

import io.metersphere.sdk.dto.BaseCondition;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = false)
public class AssociatePlanPageRequest extends BaseCondition {


    @Schema(description = "功能用例id", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "{functional_case_comment.case_id.not_blank}")
    private String caseId;


    @Min(value = 1, message = "{pagination.page.min}")
    @Schema(description =  "当前页码")
    private int current;

    @Min(value = 5, message = "{pagination.page_size.min}")
    @Max(value = 500, message = "{pagination.page_size.max}")
    @Schema(description =  "每页显示条数")
    private int pageSize;

    @Schema(description = "要包含的测试计划ID")
    private List<String> includeTestPlanIds;
}
