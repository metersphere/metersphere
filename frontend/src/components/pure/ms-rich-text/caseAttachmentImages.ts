import MSR from '@/api/http/index';

const attachmentPath = /^\/(?:attachment|review\/functional\/case)\/download\/file\/[\w-]+\/[\w-]+\/([a-zA-Z01]+)$/;
const booleanSuffix = /^(?:true|false|on|off|yes|no|[01])$/i;

export function caseAttachmentPath(source?: string) {
  if (!source) return undefined;
  try {
    const url = new URL(source, window.location.origin);
    const flag = attachmentPath.exec(url.pathname)?.[1];
    if (url.origin === window.location.origin && /^https?:$/.test(url.protocol) && flag && booleanSuffix.test(flag)) {
      return url.pathname + url.search;
    }
  } catch {
    // 无效的地址继续交给原图片展示逻辑。
  }
  return undefined;
}

export async function loadCaseAttachment(path: string, signal?: AbortSignal) {
  const blob = await MSR.get<Blob>(
    { url: path, responseType: 'blob', signal },
    { isTransformResponse: false, errorMessageMode: 'none', ignoreCancelToken: true }
  );
  if (!signal?.aborted && blob instanceof Blob && blob.size && !/json|html/i.test(blob.type)) {
    return URL.createObjectURL(blob);
  }
  return undefined;
}
