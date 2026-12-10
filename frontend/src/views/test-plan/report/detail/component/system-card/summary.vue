<template>
  <div
    :class="`${
      hasAnyPermission(['PROJECT_TEST_PLAN_REPORT:READ+UPDATE']) && !shareId ? '' : 'cursor-not-allowed'
    } w-full`"
  >
    <MsRichText
      ref="msRichTextRef"
      v-model:raw="innerSummary.content"
      v-model:filedIds="innerSummary.richTextTmpFileIds"
      :upload-image="handleUploadImage"
      :preview-url="`${ReportPlanPreviewImageUrl}/${appStore.currentProjectId}`"
      class="mt-[8px]"
      :editable="props.canEdit"
      :auto-focus="autoFocus"
      @click="handleRichClick"
      @update="emit('handleSetSave')"
    />
    <MsFormItemSub
      v-if="hasAnyPermission(['PROJECT_TEST_PLAN_REPORT:READ+UPDATE']) && !shareId && props.canEdit && props.isPreview"
      :text="t('report.detail.oneClickSummary')"
      :show-fill-icon="true"
      @fill="handleSummary"
    />
  </div>

  <div
    v-show="hasAnyPermission(['PROJECT_TEST_PLAN_REPORT:READ+UPDATE']) && !shareId && props.canEdit"
    class="mt-[16px] flex items-center gap-[12px]"
  >
    <a-button type="primary" @click="handleUpdateReportDetail">{{ t('common.save') }}</a-button>
    <a-button type="secondary" @click="handleCancel">{{ t('common.cancel') }}</a-button>
  </div>
</template>

<script setup lang="ts">
  import { escape } from 'lodash-es';

  import MsRichText from '@/components/pure/ms-rich-text/MsRichText.vue';
  import MsFormItemSub from '@/components/business/ms-form-item-sub/index.vue';

  import { editorUploadFile } from '@/api/modules/test-plan/report';
  import { ReportPlanPreviewImageUrl } from '@/api/requrls/test-plan/report';
  import { useI18n } from '@/hooks/useI18n';
  import { useAppStore } from '@/store';
  import { hasAnyPermission } from '@/utils/permission';

  import type { customValueForm, PlanReportDetail } from '@/models/testPlan/testPlanReport';

  import { getSummaryDetail } from '@/views/test-plan/report/utils';

  const { t } = useI18n();
  const appStore = useAppStore();

  const props = defineProps<{
    richText: customValueForm;
    shareId?: string;
    isPlanGroup: boolean;
    detail: PlanReportDetail;
    canEdit: boolean;
    isPreview?: boolean;
  }>();

  const emit = defineEmits<{
    (e: 'updateSummary', form: customValueForm): void;
    (e: 'cancel'): void;
    (e: 'handleClick'): void;
    (e: 'handleSetSave'): void;
    (e: 'handleSummary', content: string): void;
  }>();

  const innerSummary = ref(props.richText);
  const autoFocus = ref<boolean>(false);
  function handleCancel() {
    autoFocus.value = false;
    emit('cancel');
  }

  function handleUpdateReportDetail() {
    autoFocus.value = false;
    emit('updateSummary', innerSummary.value);
  }

  async function handleUploadImage(file: File) {
    const { data } = await editorUploadFile({
      fileList: [file],
    });
    return data;
  }

  function getResultText(isPass: boolean, text: string) {
    const successColor = 'rgb(76, 217, 100)';
    const errorColor = 'rgb(255, 59, 48)';
    const color = isPass ? successColor : errorColor;
    return `<strong><span style="color: ${color}" color="${color}" fontsize="">${text}</span></strong>`;
  }

  function formatSummaryCase(type: string, detail: ReturnType<typeof getSummaryDetail>, bugs: number) {
    if (!detail.caseTotal) return '';
    return t('report.summary.case', {
      type: t(type),
      total: detail.caseTotal,
      executed: detail.hasExecutedCase,
      pending: detail.pending,
      executionRate: detail.apiExecutedRate,
      success: detail.success,
      passRate: detail.successRate,
      bugs,
    });
  }

  function formatThresholdResult(isPass: boolean) {
    return getResultText(isPass, t(isPass ? 'report.summary.thresholdMet' : 'report.summary.thresholdMissed'));
  }

  const summaryContent = computed(() => {
    const { functionalCount, apiCaseCount, apiScenarioCount } = props.detail;
    const functionalCaseDetail = getSummaryDetail(functionalCount);
    const apiCaseDetail = getSummaryDetail(apiCaseCount);
    const apiScenarioDetail = getSummaryDetail(apiScenarioCount);
    const allCaseTotal = functionalCaseDetail.caseTotal + apiCaseDetail.caseTotal + apiScenarioDetail.caseTotal;
    const allHasExecutedCase =
      functionalCaseDetail.hasExecutedCase + apiCaseDetail.hasExecutedCase + apiScenarioDetail.hasExecutedCase;
    const allSuccessCase = functionalCaseDetail.success + apiCaseDetail.success + apiScenarioDetail.success;
    const allSuccessCount = (allSuccessCase / allCaseTotal) * 100;
    const allSuccessRate = Number.isNaN(allSuccessCount) ? '0' : allSuccessCount.toFixed(2);
    const name = `<strong>${escape(props.detail.testPlanName)}</strong>`;

    if (props.isPlanGroup) {
      const group = t('report.summary.group', {
        plans: props.detail.planCount,
        passed: props.detail.passCountOfPlan,
        failed: props.detail.failCountOfPlan,
        cases: props.detail.caseTotal,
        executed: allHasExecutedCase,
        success: allSuccessCase,
        rate: allSuccessRate,
        bugs: props.detail.bugCount,
      });
      const children = (props.detail.children || []).map((item) => {
        const functional = getSummaryDetail(item.functionalCount);
        const api = getSummaryDetail(item.apiCaseCount);
        const scenario = getSummaryDetail(item.apiScenarioCount);
        const summary = t('report.summary.child', {
          name: escape(item.testPlanName),
          cases: item.caseTotal,
          executed: functional.hasExecutedCase + api.hasExecutedCase + scenario.hasExecutedCase,
          success: functional.success + api.success + scenario.success,
          rate: item.passRate,
          result: formatThresholdResult(Number(item.passRate) >= Number(item.passThreshold)),
          threshold: item.passThreshold,
        });
        return `<p><span style="color: rgb(24, 43, 80); font-size: 14px">▪ ${summary}</span></p>`;
      });
      return `<p>${name} <span style="color: rgb(24, 43, 80); font-size: 14px">${group}</span></p>${children.join('')}`;
    }

    const isPass = Number(allSuccessRate) >= Number(props.detail.passThreshold);
    const plan = t('report.summary.plan', {
      name,
      cases: allCaseTotal,
      executed: allHasExecutedCase,
      success: allSuccessCase,
      rate: allSuccessRate,
      result: formatThresholdResult(isPass),
      threshold: props.detail.passThreshold,
      release: getResultText(isPass, t(isPass ? 'report.summary.releaseMet' : 'report.summary.releaseMissed')),
    });
    const cases = [
      formatSummaryCase('report.summary.functional', functionalCaseDetail, props.detail.functionalBugCount),
      formatSummaryCase('report.summary.api', apiCaseDetail, props.detail.apiBugCount),
      formatSummaryCase('report.summary.scenario', apiScenarioDetail, props.detail.scenarioBugCount),
    ].filter(Boolean);
    return `<p><span>${[plan, ...cases].join('<br>')}</span></p>`;
  });

  function handleSummary() {
    emit('handleSummary', summaryContent.value);
  }

  const msRichTextRef = ref<InstanceType<typeof MsRichText>>();

  function handleRichClick() {
    if (!props.shareId) {
      autoFocus.value = true;
      emit('handleClick');
    }
  }

  watch(
    () => props.richText,
    (val) => {
      if (val) {
        innerSummary.value = { ...val };
      }
    },
    {
      deep: true,
    }
  );
</script>

<style scoped></style>
