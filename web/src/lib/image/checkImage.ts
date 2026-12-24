import { IMAGE_RULES } from '@gachibook/shared';

export type ImageProblem = 'type' | 'bytes' | 'side';

/** 올리기 전에 사진 조건을 미리 확인한다. 문제가 없으면 null이다. 최종 판단은 서버가 한다 (001 FR-021) */
export async function checkImage(file: File): Promise<ImageProblem | null> {
  if (!IMAGE_RULES.types.some((type) => type === file.type)) {
    return 'type';
  }
  if (file.size > IMAGE_RULES.maxBytes) {
    return 'bytes';
  }
  const size = await readSize(file);
  if (!size) {
    return 'type';
  }
  return Math.max(size.width, size.height) > IMAGE_RULES.maxSide ? 'side' : null;
}

async function readSize(file: File): Promise<{ width: number; height: number } | null> {
  const url = URL.createObjectURL(file);
  try {
    const image = new Image();
    const loaded = new Promise<boolean>((resolve) => {
      image.onload = () => resolve(true);
      image.onerror = () => resolve(false);
    });
    image.src = url;
    return (await loaded) ? { width: image.naturalWidth, height: image.naturalHeight } : null;
  } finally {
    URL.revokeObjectURL(url);
  }
}
