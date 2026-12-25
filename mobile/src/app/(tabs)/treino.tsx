import { tr } from '@/i18n';
import { ComingSoon } from '@/ui/coming-soon';

export default function GymTab() {
  return <ComingSoon title={tr('Treino')} description={tr('Biblioteca de exercícios, treino ativo e histórico.')} />;
}
