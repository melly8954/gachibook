type SwitchProps = {
  checked: boolean;
  /** 화면 낭독기가 읽는 이름. 켜고 끄는 대상을 함께 적는다. 예: 공예 숨김 */
  label: string;
  disabled?: boolean;
  onChange: (checked: boolean) => void;
};

/** 누르면 바로 저장하는 켜고 끄기 */
export function Switch({ checked, label, disabled, onChange }: SwitchProps) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={label}
      disabled={disabled}
      onClick={() => onChange(!checked)}
      className="group inline-flex h-6 w-11 shrink-0 items-center rounded-pill bg-input-border p-0.5 align-middle aria-checked:bg-primary disabled:opacity-40"
    >
      <span className="size-5 rounded-pill bg-background transition-transform group-aria-checked:translate-x-5" />
    </button>
  );
}
