<template>
  <div ref="container" v-dompurify-html="renderHtml"></div>
</template>

<script setup lang="ts">
  import { computed, nextTick, ref, watchEffect } from 'vue';

  import { caseAttachmentPath, loadCaseAttachment } from './caseAttachmentImages';

  const props = defineProps<{ html?: string; hideCaseImages?: boolean }>();
  const container = ref<HTMLElement>();
  const sourceAttribute = 'data-ms-case-attachment-src';

  const renderHtml = computed(() => {
    const template = document.createElement('template');
    template.innerHTML = props.html ?? '';
    template.content.querySelectorAll('img').forEach((image) => {
      image.removeAttribute(sourceAttribute);
      const path = caseAttachmentPath(image.getAttribute('src') ?? undefined);
      if (!path) return;
      if (props.hideCaseImages) {
        image.remove();
      } else {
        image.removeAttribute('src');
        image.removeAttribute('srcset');
        image.setAttribute(sourceAttribute, path);
      }
    });
    return template.innerHTML;
  });

  watchEffect(
    async (onCleanup) => {
      if (!renderHtml.value || props.hideCaseImages || !container.value) return;
      const controller = new AbortController();
      const urls: string[] = [];
      onCleanup(() => {
        controller.abort();
        urls.forEach((url) => URL.revokeObjectURL(url));
      });
      await nextTick();
      if (controller.signal.aborted || !container.value) return;
      container.value.querySelectorAll<HTMLImageElement>('img[data-ms-case-attachment-src]').forEach(async (image) => {
        const path = caseAttachmentPath(image.getAttribute(sourceAttribute) ?? undefined);
        if (!path) return;
        try {
          const url = await loadCaseAttachment(path, controller.signal);
          if (!url) return;
          if (controller.signal.aborted) {
            URL.revokeObjectURL(url);
          } else {
            urls.push(url);
            image.src = url;
          }
        } catch {
          // 图片读取失败时保留替代文字。
        }
      });
    },
    { flush: 'post' }
  );
</script>
