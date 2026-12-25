/** Peças de tela reaproveitadas: botões, campo de texto e cartão, no visual do FitCrat. */
import type { ReactNode } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, Text, TextInput, View, type TextInputProps, type ViewStyle } from 'react-native';

import { colors, radius } from '@/theme';

type ButtonProps = {
  title: string;
  onPress: () => void;
  kind?: 'primary' | 'outline' | 'text' | 'danger';
  loading?: boolean;
  disabled?: boolean;
  icon?: ReactNode;
  style?: ViewStyle;
};

export function Button({ title, onPress, kind = 'primary', loading, disabled, icon, style }: ButtonProps) {
  const off = disabled || loading;
  return (
    <Pressable
      accessibilityRole="button"
      onPress={onPress}
      disabled={off}
      style={({ pressed }) => [
        styles.button,
        kind === 'primary' && styles.primary,
        kind === 'outline' && styles.outline,
        (kind === 'text' || kind === 'danger') && styles.text,
        off && { opacity: 0.55 },
        pressed && { opacity: 0.8 },
        style,
      ]}>
      {loading ? (
        <ActivityIndicator color={kind === 'primary' ? colors.white : colors.primary} />
      ) : (
        <View style={styles.row}>
          {icon}
          <Text
            style={[
              styles.label,
              { color: kind === 'primary' ? colors.white : kind === 'danger' ? colors.error : kind === 'outline' ? colors.ink : colors.primary },
            ]}>
            {title}
          </Text>
        </View>
      )}
    </Pressable>
  );
}

export function Field({ label, ...props }: TextInputProps & { label: string }) {
  return (
    <View style={{ gap: 6 }}>
      <Text style={styles.fieldLabel}>{label}</Text>
      <TextInput placeholderTextColor={colors.inkSoft} style={styles.input} accessibilityLabel={label} {...props} />
    </View>
  );
}

export function Card({ children, style }: { children: ReactNode; style?: ViewStyle }) {
  return <View style={[styles.card, style]}>{children}</View>;
}

const styles = StyleSheet.create({
  button: { minHeight: 52, borderRadius: radius.small, alignItems: 'center', justifyContent: 'center', paddingHorizontal: 16 },
  primary: { backgroundColor: colors.primary },
  outline: { borderWidth: 1, borderColor: colors.hairline, backgroundColor: colors.white },
  text: { minHeight: 44 },
  row: { flexDirection: 'row', alignItems: 'center', gap: 12 },
  label: { fontSize: 16, fontWeight: '700' },
  fieldLabel: { fontSize: 14, color: colors.inkSoft },
  input: {
    minHeight: 52, borderWidth: 1, borderColor: colors.hairline, borderRadius: radius.small,
    paddingHorizontal: 14, fontSize: 16, color: colors.ink, backgroundColor: colors.white,
  },
  card: { backgroundColor: colors.mint, borderRadius: radius.medium, padding: 16 },
});
