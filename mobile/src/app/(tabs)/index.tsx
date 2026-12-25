import { tr } from '@/i18n';
import { ComingSoon } from '@/ui/coming-soon';

export default function HomeTab() {
  return <ComingSoon title={tr('Início')} description={tr('Resumo do dia: calorias, treino e última corrida.')} />;
}
