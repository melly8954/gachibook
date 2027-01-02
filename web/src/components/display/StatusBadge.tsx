/** 상태 색의 바탕과 글자 (ui-design 2장) */
export const TONES = {
  yellow: 'bg-badge-yellow text-badge-yellow-text',
  green: 'bg-badge-green text-badge-green-text',
  blue: 'bg-badge-blue text-badge-blue-text',
  gray: 'bg-badge-gray text-badge-gray-text',
};

type StatusBadgeProps = {
  tone: keyof typeof TONES;
  /** packages/shared의 STATUS_LABELS에 있는 이름. 화면마다 따로 적지 않는다 (001 FR-014) */
  label: string;
};

/** 상태 이름표. 상태마다의 색은 ui-design 2장을 따른다 */
export function StatusBadge({ tone, label }: StatusBadgeProps) {
  return <span className={`inline-flex h-6 items-center rounded-pill px-2 text-label ${TONES[tone]}`}>{label}</span>;
}
