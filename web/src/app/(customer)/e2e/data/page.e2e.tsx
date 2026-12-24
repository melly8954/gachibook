import { DataProbe } from '@/app/(customer)/e2e/DataProbe';

export default function Page() {
  return <DataProbe api="/api/e2e/data" />;
}
