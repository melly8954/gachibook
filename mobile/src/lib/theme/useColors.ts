import { colors } from '@gachibook/design-tokens';
import { useColorScheme } from 'nativewind';

/** className을 받지 않는 곳(아이콘, 하단 탭, 입력 칸 안내 글)에 쓰는 지금 화면 모드의 색 */
export const useColors = () => colors[useColorScheme().colorScheme === 'dark' ? 'dark' : 'light'];
