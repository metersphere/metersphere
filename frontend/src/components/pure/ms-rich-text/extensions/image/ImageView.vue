<script lang="ts" setup>
  import { computed, onMounted, ref, watch } from 'vue';

  import { useI18n } from '@/hooks/useI18n';

  import { caseAttachmentPath, loadCaseAttachment } from '../../caseAttachmentImages';
  import Image from './index';
  import type { Decoration, Editor, Node, Node as ProseMirrorNode } from '@halo-dev/richtext-editor';
  import { NodeViewWrapper } from '@halo-dev/richtext-editor';

  const { t } = useI18n();
  const props = defineProps<{
    editor: Editor;
    node: any;
    decorations: Decoration[];
    selected: boolean;
    extension: Node<any, any>;
    getPos: () => number;
    updateAttributes: (attributes: Record<string, any>) => void;
    deleteNode: () => void;
  }>();

  const src = computed({
    get: () => {
      return props.node?.attrs.src;
    },
    set: (newSrc: string) => {
      props.updateAttributes({
        src: newSrc,
      });
    },
  });

  const alt = computed({
    get: () => {
      return props.node?.attrs.alt;
    },
    set: (newAlt: string) => {
      props.updateAttributes({ alt: newAlt });
    },
  });

  const imagePath = computed(() => caseAttachmentPath(src.value));
  const objectUrl = ref<string>();
  const displaySrc = computed(() => (imagePath.value ? objectUrl.value : src.value));

  watch(
    imagePath,
    async (path, _, onCleanup) => {
      objectUrl.value = undefined;
      if (!path) return;
      const controller = new AbortController();
      let url: string | undefined;
      onCleanup(() => {
        controller.abort();
        if (url) URL.revokeObjectURL(url);
      });
      try {
        url = await loadCaseAttachment(path, controller.signal);
        if (!controller.signal.aborted) {
          objectUrl.value = url;
        } else if (url) {
          URL.revokeObjectURL(url);
        }
      } catch {
        // 图片读取失败时保留编辑器中的原始地址。
      }
    },
    { immediate: true }
  );

  const href = computed({
    get: () => {
      return props.node?.attrs.href;
    },
    set: (newHref: string) => {
      props.updateAttributes({ href: newHref });
    },
  });

  // 请求成功的文件id
  const fileId = computed({
    get: () => {
      return props.node?.attrs.fileId;
    },
    set: (newFileId: string) => {
      props.updateAttributes({ fileId: newFileId });
    },
  });

  function handleSetFocus() {
    props.editor.commands.setNodeSelection(props.getPos());
  }

  const aspectRatio = ref<number>(0);
  const inputRef = ref();
  const resizeRef = ref<HTMLDivElement>();

  function onImageLoaded() {
    if (!resizeRef.value) return;
    aspectRatio.value = resizeRef.value.clientWidth / resizeRef.value.clientHeight;
  }

  onMounted(() => {
    if (!src.value) {
      inputRef.value.focus();
      return;
    }

    if (!resizeRef.value) return;

    let startX: number;
    let startWidth: number;

    function doDrag(e: MouseEvent) {
      if (!resizeRef.value) return;

      const newWidth = Math.min(startWidth + e.clientX - startX, resizeRef.value.parentElement?.clientWidth || 0);

      const width = `${newWidth.toFixed(0)}px`;
      const height = `${(newWidth / aspectRatio.value).toFixed(0)}px`;
      props.editor
        .chain()
        .updateAttributes(Image.name, { width, height })
        .setNodeSelection(props.getPos())
        .focus()
        .run();
    }

    function stopDrag() {
      document.documentElement.removeEventListener('mousemove', doDrag, false);
      document.documentElement.removeEventListener('mouseup', stopDrag, false);
    }

    resizeRef.value.addEventListener('mousedown', function (e) {
      startX = e.clientX;
      startWidth = resizeRef.value?.clientWidth || 1;
      document.documentElement.addEventListener('mousemove', doDrag, false);
      document.documentElement.addEventListener('mouseup', stopDrag, false);
    });
  });
</script>

<template>
  <node-view-wrapper as="div" class="inline-block w-full">
    <div v-if="!src" class="w-full p-1.5">
      <input
        ref="inputRef"
        v-model.lazy="src"
        class="block w-full rounded-md border border-gray-300 bg-gray-50 px-2 py-1.5 text-sm text-gray-900 focus:border-blue-500 focus:ring-blue-500"
        :placeholder="t('editor.placeholder.alt_input')"
        tabindex="-1"
        @focus="handleSetFocus"
      />
    </div>
    <div
      v-else
      ref="resizeRef"
      class="relative inline-block max-w-full resize-x overflow-hidden rounded-md text-center"
      :class="{
        'rounded ring-2': selected,
      }"
      :style="{
        width: node.attrs.width,
        height: node.attrs.height,
      }"
    >
      <img
        :src="displaySrc"
        :title="node.attrs.title"
        :alt="alt"
        :href="href"
        class="h-full w-full"
        @load="onImageLoaded"
      />
    </div>
  </node-view-wrapper>
</template>
