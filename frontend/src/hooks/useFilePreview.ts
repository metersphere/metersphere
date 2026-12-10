import { ref, watch } from 'vue';

import { getFilePreview } from '@/api/modules/project-management/fileManagement';

function readSvgPreview(blob: Blob): Promise<string> {
  // Use a data URL so opening an uploaded SVG as a document does not give it the application's origin.
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(reader.result as string);
    reader.onerror = () => reject(reader.error);
    reader.readAsDataURL(blob.slice(0, blob.size, 'image/svg+xml'));
  });
}

export default function useFilePreview(getUrl: () => string | undefined, isSvg: () => boolean, onError?: () => void) {
  const src = ref<string>();

  watch(
    [getUrl, isSvg],
    async ([url, svg], _, onCleanup) => {
      src.value = undefined;
      if (!url) {
        return;
      }

      const controller = new AbortController();
      let objectUrl: string | undefined;
      onCleanup(() => {
        controller.abort();
        if (objectUrl) {
          URL.revokeObjectURL(objectUrl);
        }
      });

      try {
        const blob = await getFilePreview(url, controller.signal);
        const svgUrl = svg ? await readSvgPreview(blob) : undefined;
        if (!controller.signal.aborted) {
          objectUrl = svg ? undefined : URL.createObjectURL(blob);
          src.value = svgUrl ?? objectUrl;
        }
      } catch {
        if (!controller.signal.aborted) {
          onError?.();
        }
      }
    },
    { immediate: true }
  );

  return src;
}
