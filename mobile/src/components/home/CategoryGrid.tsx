import type { components } from '@gachibook/api-types';
import { useRouter } from 'expo-router';
import { useState } from 'react';
import { Pressable, View } from 'react-native';

import { categoryBackground, categoryIcon } from '@/components/category/CategoryIcon';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { useColors } from '@/lib/theme/useColors';

type Category = components['schemas']['PublicCategoryList']['items'][number];

/** 처음에 보이는 개수. 한 줄에 4개씩 두 줄이다 (010 C-01) */
const FOLDED_COUNT = 8;

/** 홈의 카테고리 (010 C-01) */
export function CategoryGrid({ categories }: { categories: Category[] }) {
  const router = useRouter();
  const colors = useColors();
  const [unfolded, setUnfolded] = useState(false);
  const shown = unfolded ? categories : categories.slice(0, FOLDED_COUNT);
  return (
    <View className="gap-2">
      <View className="-mx-1.5 flex-row flex-wrap gap-y-5">
        {shown.map(({ id, name, icon }, index) => {
          const Icon = categoryIcon(icon);
          return (
            <Pressable
              key={id}
              accessibilityRole="link"
              accessibilityLabel={name}
              onPress={() => router.push({ pathname: '/programs', params: { categoryId: id } })}
              className="w-1/4 items-center gap-2 px-1.5"
            >
              <View className={`size-16 items-center justify-center rounded-card ${categoryBackground(index)}`}>
                <Icon color={colors.text} size={28} />
              </View>
              <AppText variant="caption" className="text-center">
                {name}
              </AppText>
            </Pressable>
          );
        })}
      </View>
      {categories.length > FOLDED_COUNT && (
        <Button variant="text" onPress={() => setUnfolded(!unfolded)}>
          {unfolded ? '접기' : '전체 보기'}
        </Button>
      )}
    </View>
  );
}
