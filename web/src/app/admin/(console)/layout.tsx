import { AdminConsole } from '@/components/admin/AdminConsole';

export default function ConsoleLayout({ children }: { children: React.ReactNode }) {
  return <AdminConsole>{children}</AdminConsole>;
}
