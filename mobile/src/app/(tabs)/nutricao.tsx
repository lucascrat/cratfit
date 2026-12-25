import { tr } from '@/i18n';
import { ComingSoon } from '@/ui/coming-soon';

export default function NutritionTab() {
  return <ComingSoon title={tr('Nutrição')} description={tr('Diário alimentar, contagem de calorias e água.')} />;
}
