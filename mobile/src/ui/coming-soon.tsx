/** Aba que ainda vai ser feita nas próximas partes. */
import { StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { tr } from '@/i18n';
import { colors } from '@/theme';

export function ComingSoon({ title, description }: { title: string; description: string }) {
  return (
    <SafeAreaView style={styles.wrap} edges={['top']}>
      <View style={{ alignItems: 'center', gap: 8 }}>
        <Text style={styles.title}>{title}</Text>
        <Text style={styles.text}>{description}</Text>
        <Text style={styles.soon}>{tr('Em construção')}</Text>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, justifyContent: 'center', padding: 24, backgroundColor: colors.white },
  title: { fontSize: 28, fontWeight: '700', color: colors.primary },
  text: { fontSize: 16, color: colors.inkSoft, textAlign: 'center' },
  soon: { fontSize: 12, color: colors.inkSoft, opacity: 0.7 },
});
