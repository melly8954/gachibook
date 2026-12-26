import type { components } from '@gachibook/api-types';
import {
  Amphora,
  BookOpen,
  Brush,
  CakeSlice,
  Camera,
  ChefHat,
  Coffee,
  CookingPot,
  Croissant,
  Dumbbell,
  Flame,
  Flower,
  Gem,
  Hammer,
  Leaf,
  Music,
  Palette,
  Pencil,
  Scissors,
  Shapes,
  Shirt,
  Sparkles,
  Sprout,
  Wine,
  type LucideIcon,
} from 'lucide-react';

export type CategoryIconName = components['schemas']['AdminCategory']['icon'];

// 서버가 아이콘을 더하면 여기서 타입 검사가 실패해 빠뜨리지 않는다 (003 research R6)
const ICONS: Record<CategoryIconName, { Icon: LucideIcon; label: string }> = {
  AMPHORA: { Icon: Amphora, label: '항아리' },
  CHEF_HAT: { Icon: ChefHat, label: '요리사 모자' },
  COOKING_POT: { Icon: CookingPot, label: '냄비' },
  CROISSANT: { Icon: Croissant, label: '크루아상' },
  CAKE_SLICE: { Icon: CakeSlice, label: '조각 케이크' },
  PALETTE: { Icon: Palette, label: '팔레트' },
  BRUSH: { Icon: Brush, label: '붓' },
  LEAF: { Icon: Leaf, label: '잎' },
  PENCIL: { Icon: Pencil, label: '연필' },
  SCISSORS: { Icon: Scissors, label: '가위' },
  HAMMER: { Icon: Hammer, label: '망치' },
  GEM: { Icon: Gem, label: '보석' },
  SHIRT: { Icon: Shirt, label: '옷' },
  FLOWER: { Icon: Flower, label: '꽃' },
  SPROUT: { Icon: Sprout, label: '새싹' },
  FLAME: { Icon: Flame, label: '불꽃' },
  MUSIC: { Icon: Music, label: '음표' },
  DUMBBELL: { Icon: Dumbbell, label: '아령' },
  BOOK_OPEN: { Icon: BookOpen, label: '책' },
  COFFEE: { Icon: Coffee, label: '커피' },
  WINE: { Icon: Wine, label: '와인잔' },
  CAMERA: { Icon: Camera, label: '카메라' },
  SPARKLES: { Icon: Sparkles, label: '반짝임' },
  SHAPES: { Icon: Shapes, label: '도형' },
};

/** 고를 수 있는 아이콘의 값과 이름 */
export const CATEGORY_ICONS = (Object.keys(ICONS) as CategoryIconName[]).map((name) => ({
  name,
  label: ICONS[name].label,
}));

// 바탕색은 표시 순서에 따라 돌려 쓴다 (ui-design 2장)
const BACKGROUNDS = [
  'bg-category-1',
  'bg-category-2',
  'bg-category-3',
  'bg-category-4',
  'bg-category-5',
  'bg-category-6',
];

/** 표시 순서(0부터)에 맞는 카테고리 바탕색 클래스 */
export const categoryBackground = (index: number) => BACKGROUNDS[index % BACKGROUNDS.length];

/** 대체 이미지처럼 아이콘 자체를 받는 부품에 넘길 카테고리 아이콘 */
export const categoryIcon = (name: CategoryIconName): LucideIcon => ICONS[name].Icon;

/** 카테고리 아이콘. 늘 카테고리 이름과 함께 쓰므로 화면 낭독기에는 읽히지 않는다 */
export function CategoryIcon({ name, className = 'size-5' }: { name: CategoryIconName; className?: string }) {
  const { Icon } = ICONS[name];
  return <Icon aria-hidden className={className} />;
}
