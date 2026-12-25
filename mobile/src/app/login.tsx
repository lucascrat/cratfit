/** Entrar ou criar conta: e-mail e senha, Google e (no iPhone) Apple. Mesmo visual da tela do app Android. */
import AntDesign from '@expo/vector-icons/AntDesign';
import * as AppleAuthentication from 'expo-apple-authentication';
import { Image } from 'expo-image';
import { LinearGradient } from 'expo-linear-gradient';
import { useEffect, useState } from 'react';
import { KeyboardAvoidingView, Platform, ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { appleAvailable, googleEnabled, login, loginWithApple, loginWithGoogle, register, validate } from '@/auth/auth';
import { tr } from '@/i18n';
import { colors, photos, radius } from '@/theme';
import { Button, Field } from '@/ui/controls';
import { TermsNotice } from '@/ui/terms';

export default function LoginScreen() {
  const [registerMode, setRegisterMode] = useState(false);
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [apple, setApple] = useState(false);

  useEffect(() => { void appleAvailable().then(setApple); }, []);

  async function run(action: () => Promise<unknown>) {
    if (loading) return;
    setLoading(true);
    setError(null);
    try { await action(); }
    catch (e) { setError(e instanceof Error ? e.message : tr('Erro inesperado')); }
    finally { setLoading(false); }
  }

  function submit() {
    const problem = validate(name, email, password, registerMode);
    if (problem) { setError(problem); return; }
    void run(() => (registerMode ? register(name, email, password) : login(email, password)));
  }

  return (
    <SafeAreaView style={{ flex: 1, backgroundColor: colors.white }}>
      <KeyboardAvoidingView style={{ flex: 1 }} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
        <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
          <View style={styles.hero}>
            <LinearGradient colors={[colors.primary, '#4ADE80']} style={StyleSheet.absoluteFill} />
            <Image source={photos.gym} style={StyleSheet.absoluteFill} contentFit="cover" transition={200} />
            <LinearGradient colors={['transparent', 'rgba(0,0,0,0.65)']} style={StyleSheet.absoluteFill} />
            <View style={styles.heroText}>
              <Text style={styles.brand}>FitCrat</Text>
              <Text style={styles.tagline}>{tr('Corrida • Treino • Nutrição')}</Text>
            </View>
          </View>

          <View style={{ gap: 12 }}>
            {registerMode && <Field label={tr('Nome')} value={name} onChangeText={setName} autoComplete="name" textContentType="name" />}
            <Field
              label={tr('E-mail')} value={email} onChangeText={setEmail}
              keyboardType="email-address" autoCapitalize="none" autoComplete="email" textContentType="emailAddress"
            />
            <Field
              label={tr('Senha')} value={password} onChangeText={setPassword} secureTextEntry
              autoComplete={registerMode ? 'new-password' : 'current-password'}
              textContentType={registerMode ? 'newPassword' : 'password'}
              onSubmitEditing={submit}
            />
          </View>

          {error && <Text style={styles.error} accessibilityRole="alert">{error}</Text>}

          <View style={{ gap: 8, marginTop: 8 }}>
            <Button title={registerMode ? tr('Criar conta') : tr('Entrar')} onPress={submit} loading={loading} />
            {apple && (
              <AppleAuthentication.AppleAuthenticationButton
                buttonType={registerMode ? AppleAuthentication.AppleAuthenticationButtonType.SIGN_UP : AppleAuthentication.AppleAuthenticationButtonType.SIGN_IN}
                buttonStyle={AppleAuthentication.AppleAuthenticationButtonStyle.BLACK}
                cornerRadius={radius.small}
                style={{ height: 52 }}
                onPress={() => void run(loginWithApple)}
              />
            )}
            {googleEnabled && (
              <Button
                kind="outline" title={tr('Continuar com Google')} disabled={loading}
                icon={<AntDesign name="google" size={20} color="#4285F4" />}
                onPress={() => void run(loginWithGoogle)}
              />
            )}
            <Button
              kind="text" title={registerMode ? tr('Já tenho conta') : tr('Criar uma conta')}
              onPress={() => { setRegisterMode(!registerMode); setError(null); }}
            />
          </View>
          <TermsNotice />
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  content: { flexGrow: 1, justifyContent: 'center', padding: 24, gap: 16 },
  hero: { height: 200, borderRadius: radius.large, overflow: 'hidden', marginBottom: 12 },
  heroText: { position: 'absolute', left: 20, bottom: 20 },
  brand: { color: colors.white, fontSize: 40, fontWeight: '700' },
  tagline: { color: 'rgba(255,255,255,0.9)', fontSize: 15 },
  error: { color: colors.error, fontSize: 14 },
});
