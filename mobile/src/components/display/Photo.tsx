import type { LucideIcon } from 'lucide-react-native';
import ImageIcon from 'lucide-react-native/icons/image';
import { useState } from 'react';
import { Image, View } from 'react-native';

import { categoryBackground } from '@/components/category/CategoryIcon';
import { useColors } from '@/lib/theme/useColors';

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
        className={`items-center justify-center ${categoryBackground(categoryOrder)} ${className}`}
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
