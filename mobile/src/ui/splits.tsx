import { StyleSheet, Text, View } from 'react-native';

import { tr } from '@/i18n';
import { colors } from '@/theme';
import { Card } from '@/ui/controls';
import { fmtDuration, formatPace } from '@/util/format';

export function Splits({ splits, splitM }: { splits: number[]; splitM: number }) {
  if (splits.length === 0) return null;
  const fastest = Math.min(...splits);
  return (
    <Card style={{ gap: 8 }}>
      <Text style={styles.title}>{tr('Parciais')}</Text>
      {splits.map((sec, i) => (
        <View key={i} style={styles.row}>
          <Text style={styles.label}>{splitM === 1000 ? `${i + 1} km` : `${(i + 1) * splitM} m`}</Text>
          <View style={styles.track}><View style={[styles.bar, { width: `${(fastest / sec) * 100}%`, backgroundColor: sec === fastest ? colors.primary : '#86D7A4' }]} /></View>
          <Text style={styles.time}>{fmtDuration(sec)}</Text>
          <Text style={styles.label}>{formatPace(sec, splitM / 1000)}/km</Text>
        </View>
      ))}
    </Card>
  );
}

const styles = StyleSheet.create({
  title: { fontSize: 15, fontWeight: '700', color: colors.ink },
  row: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  label: { minWidth: 52, fontSize: 13, color: colors.inkSoft },
  time: { minWidth: 40, fontSize: 13, fontWeight: '700', color: colors.ink },
  track: { flex: 1 },
  bar: { height: 8, borderRadius: 4 },
});
