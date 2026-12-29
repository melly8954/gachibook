'use client';

import { useState } from 'react';

import { ImagePicker } from '@/components/image/ImagePicker';
import type { UploadedImage } from '@/components/image/useImageUpload';
import { PageHeader } from '@/components/layout/PageHeader';

export default function Page() {
  const [images, setImages] = useState<UploadedImage[]>([]);
  return (
    <>
      <PageHeader title="사진" />
      <ImagePicker label="사진" purpose="PROGRAM" max={10} value={images} onChange={setImages} />
    </>
  );
}
