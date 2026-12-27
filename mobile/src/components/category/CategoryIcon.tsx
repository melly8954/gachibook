import type { components } from '@gachibook/api-types';
import type { LucideIcon } from 'lucide-react-native';
import Amphora from 'lucide-react-native/icons/amphora';
import BookOpen from 'lucide-react-native/icons/book-open';
import Brush from 'lucide-react-native/icons/brush';
import CakeSlice from 'lucide-react-native/icons/cake-slice';
import Camera from 'lucide-react-native/icons/camera';
import ChefHat from 'lucide-react-native/icons/chef-hat';
import Coffee from 'lucide-react-native/icons/coffee';
import CookingPot from 'lucide-react-native/icons/cooking-pot';
import Croissant from 'lucide-react-native/icons/croissant';
import Dumbbell from 'lucide-react-native/icons/dumbbell';
import Flame from 'lucide-react-native/icons/flame';
import Flower from 'lucide-react-native/icons/flower';
import Gem from 'lucide-react-native/icons/gem';
import Hammer from 'lucide-react-native/icons/hammer';
import Leaf from 'lucide-react-native/icons/leaf';
import Music from 'lucide-react-native/icons/music';
import Palette from 'lucide-react-native/icons/palette';
import Pencil from 'lucide-react-native/icons/pencil';
import Scissors from 'lucide-react-native/icons/scissors';
import Shapes from 'lucide-react-native/icons/shapes';
import Shirt from 'lucide-react-native/icons/shirt';
import Sparkles from 'lucide-react-native/icons/sparkles';
import Sprout from 'lucide-react-native/icons/sprout';
import Wine from 'lucide-react-native/icons/wine';

type CategoryIconName = components['schemas']['AdminCategory']['icon'];

// 서버가 아이콘을 더하면 여기서 타입 검사가 실패해 빠뜨리지 않는다. 목록은 웹과 같다 (003 research R6)
const ICONS: Record<CategoryIconName, LucideIcon> = {
  AMPHORA: Amphora,
  CHEF_HAT: ChefHat,
  COOKING_POT: CookingPot,
  CROISSANT: Croissant,
  CAKE_SLICE: CakeSlice,
  PALETTE: Palette,
  BRUSH: Brush,
  LEAF: Leaf,
  PENCIL: Pencil,
  SCISSORS: Scissors,
  HAMMER: Hammer,
  GEM: Gem,
  SHIRT: Shirt,
  FLOWER: Flower,
  SPROUT: Sprout,
  FLAME: Flame,
  MUSIC: Music,
  DUMBBELL: Dumbbell,
  BOOK_OPEN: BookOpen,
  COFFEE: Coffee,
  WINE: Wine,
  CAMERA: Camera,
  SPARKLES: Sparkles,
  SHAPES: Shapes,
};

const BACKGROUNDS = [
  'bg-category-1',
  'bg-category-2',
  'bg-category-3',
  'bg-category-4',
  'bg-category-5',
  'bg-category-6',
];

/** 카테고리의 표시 순서(0부터)에 맞는 바탕색 */
export const categoryBackground = (order: number): string => BACKGROUNDS[order % BACKGROUNDS.length];

/** 대체 이미지처럼 아이콘 자체를 받는 부품에 넘길 카테고리 아이콘 */
export const categoryIcon = (name: CategoryIconName): LucideIcon => ICONS[name];
