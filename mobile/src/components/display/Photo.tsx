import type { LucideIcon } from 'lucide-react-native';
import ImageIcon from 'lucide-react-native/icons/image';
import { useState } from 'react';
import { Image, View } from 'react-native';

import { useColors } from '@/lib/theme/useColors';

const BACKGROUNDS = [
  'bg-category-1',
  'bg-category-2',
  'bg-category-3',
  'bg-category-4',
  'bg-category-5',
  'bg-category-6',
];

type PhotoProps = {
  src: string | null | undefined;
  alt: string;
  /** 사진이 없을 때 쓸 카테고리의 표시 순서(0부터)와 아이콘 */
  categoryOrder?: number;
  icon?: LucideIcon;
  /** 크기와 모서리 */
  className?: string;
};

/** 사진. 없거나 불러오지 못하면 카테고리 색과 아이콘의 대체 이미지를 보인다 (001 FR-014) */
export function Photo({ src, alt, categoryOrder = 0, icon: Icon = ImageIcon, className = '' }: PhotoProps) {
  const [failedSrc, setFailedSrc] = useState<string | null>(null);
  const colors = useColors();
  if (!src || src === failedSrc) {
    return (
      <View
        accessible
        accessibilityRole="image"
        accessibilityLabel={alt}
        className={`items-center justify-center ${BACKGROUNDS[categoryOrder % BACKGROUNDS.length]} ${className}`}
      >
        <Icon color={colors.text} size={40} />
      </View>
    );
  }
  return (
    <Image
      accessible
      accessibilityRole="image"
      accessibilityLabel={alt}
      source={{ uri: src }}
      resizeMode="cover"
      onError={() => setFailedSrc(src)}
      className={className}
    />
  );
}
