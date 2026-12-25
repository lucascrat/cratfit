import { tr } from '@/i18n';
import { ComingSoon } from '@/ui/coming-soon';

export default function RunTab() {
  return <ComingSoon title={tr('Corrida')} description={tr('Gravação por GPS com mapa e histórico.')} />;
}
