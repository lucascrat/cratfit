/** Adicionar à refeição: foto do prato ou descrição (IA), busca no banco e alimentos mais usados. */
import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { ImageManipulator, SaveFormat } from 'expo-image-manipulator';
import * as ImagePicker from 'expo-image-picker';
import { router, useLocalSearchParams } from 'expo-router';
import { useCallback, useEffect, useRef, useState } from 'react';
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { analyzeImage, analyzeText, fromFood, logMeal, popularFoods, searchFoods, type Analysis, type Food } from '@/api/nutrition';
import { tr, trKey } from '@/i18n';
import { colors, radius } from '@/theme';
import { Button, Card } from '@/ui/controls';
import { localDate, num } from '@/util/format';

const MEALS = [trKey('Café da manhã'), trKey('Almoço'), trKey('Lanche'), trKey('Jantar'), trKey('Ceia')];
const mealForHour = (h: number) => MEALS[h < 10 ? 0 : h < 14 ? 1 : h < 17 ? 2 : h < 21 ? 3 : 4];

export default function AddFoodScreen() {
  const params = useLocalSearchParams<{ meal?: string; date?: string; camera?: string }>();
  const [meal, setMeal] = useState(params.meal ?? tr(mealForHour(new Date().getHours())));
  const [query, setQuery] = useState('');
  const [foods, setFoods] = useState<Food[]>([]);
  const [text, setText] = useState('');
  const [analysis, setAnalysis] = useState<Analysis | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const opened = useRef(false);
  const lastQuery = useRef('');

  const run = useCallback(async (action: () => Promise<void>) => {
    setBusy(true); setError(null);
    try { await action(); }
    catch (e) { setError(e instanceof Error ? e.message : tr('Erro inesperado')); }
    finally { setBusy(false); }
  }, []);

  useEffect(() => { popularFoods().then((f) => { if (!lastQuery.current) setFoods(f ?? []); }).catch(() => {}); }, []);

  function search(q: string) {
    setQuery(q);
    lastQuery.current = q;
    const request = q.trim().length < 2 ? popularFoods() : searchFoods(q.trim());
    request.then((f) => { if (lastQuery.current === q) setFoods(f ?? []); }).catch(() => {});
  }

  const photo = useCallback((fromCamera: boolean) => run(async () => {
    if (fromCamera && !(await ImagePicker.requestCameraPermissionsAsync()).granted) {
      throw new Error(tr('Libere a câmera nos ajustes do celular.'));
    }
    const options: ImagePicker.ImagePickerOptions = { mediaTypes: ['images'], quality: 0.8 };
    const res = fromCamera ? await ImagePicker.launchCameraAsync(options) : await ImagePicker.launchImageLibraryAsync(options);
    if (res.canceled) return;
    const asset = res.assets[0];
    // reduz a foto: o servidor recusa imagens muito grandes
    const context = ImageManipulator.manipulate(asset.uri);
    if (Math.max(asset.width, asset.height) > 1280) context.resize(asset.width >= asset.height ? { width: 1280 } : { height: 1280 });
    const saved = await (await context.renderAsync()).saveAsync({ compress: 0.7, format: SaveFormat.JPEG, base64: true });
    if (!saved.base64) throw new Error(tr('Erro inesperado'));
    setAnalysis(await analyzeImage(saved.base64));
  }), [run]);

  useEffect(() => {
    if (params.camera && !opened.current) { opened.current = true; void photo(true); }
  }, [params.camera, photo]);

  const add = (items: ReturnType<typeof fromFood>[]) => run(async () => {
    await logMeal(meal, items, params.date ?? localDate());
    router.back();
  });

  return (
    <SafeAreaView style={{ flex: 1, backgroundColor: colors.white }} edges={['bottom']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 12 }} keyboardShouldPersistTaps="handled" automaticallyAdjustKeyboardInsets>
        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ gap: 8 }}>
          {MEALS.map((key) => (
            <Pressable key={key} onPress={() => setMeal(tr(key))} style={[styles.chip, meal === tr(key) && styles.chipOn]}>
              <Text style={{ color: meal === tr(key) ? colors.white : colors.ink, fontWeight: '600' }}>{tr(key)}</Text>
            </Pressable>
          ))}
        </ScrollView>

        {error && <Text style={{ color: colors.error }} accessibilityRole="alert">{error}</Text>}
        {busy && <ActivityIndicator color={colors.primary} />}

        {analysis ? (
          <Card style={{ gap: 8 }}>
            {analysis.items.map((i, index) => (
              <View key={index} style={styles.row}>
                <View style={{ flex: 1 }}>
                  <Text style={styles.name}>{i.name}</Text>
                  <Text style={styles.soft}>{i.calories} kcal • {i.portion}</Text>
                </View>
                <Pressable hitSlop={10} accessibilityLabel={tr('Remover')} onPress={() => setAnalysis({ ...analysis, items: analysis.items.filter((_, n) => n !== index) })}>
                  <MaterialIcons name="close" size={20} color={colors.inkSoft} />
                </Pressable>
              </View>
            ))}
            {analysis.analysis_comment ? <Text style={styles.soft}>{analysis.analysis_comment}</Text> : null}
            <Button title={tr('Adicionar')} disabled={busy || analysis.items.length === 0} onPress={() => void add(analysis.items)} />
            <Button kind="text" title={tr('Cancelar')} onPress={() => setAnalysis(null)} />
          </Card>
        ) : (
          <>
            <Button title={tr('Fotografar prato')} disabled={busy} onPress={() => void photo(true)} />
            <Button kind="outline" title={tr('Escolher foto da galeria')} disabled={busy} onPress={() => void photo(false)} />
            <TextInput style={styles.input} value={text} onChangeText={setText} multiline maxLength={500}
              placeholder={tr('Ex.: 2 ovos mexidos e pão com manteiga')} placeholderTextColor={colors.inkSoft} />
            <Button kind="outline" title={tr('Analisar descrição')} disabled={busy || !text.trim()} onPress={() => void run(async () => setAnalysis(await analyzeText(text.trim())))} />
            <Text style={styles.soft}>{tr('A IA faz uma estimativa. Confira as porções antes de adicionar.')}</Text>

            <TextInput style={styles.input} value={query} onChangeText={search} placeholder={tr('Buscar alimento...')} placeholderTextColor={colors.inkSoft} />
            {foods.map((f) => (
              <Pressable key={f.id} style={styles.result} disabled={busy} onPress={() => void add([fromFood(f)])}>
                <View style={{ flex: 1 }}>
                  <Text style={styles.name}>{f.name}</Text>
                  <Text style={styles.soft}>{Math.round(num(f.calories))} kcal{f.serving_desc ? ` • ${f.serving_desc}` : ''}</Text>
                </View>
                <MaterialIcons name="add" size={24} color={colors.primary} />
              </Pressable>
            ))}
          </>
        )}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  chip: { paddingVertical: 8, paddingHorizontal: 14, borderRadius: 999, borderWidth: 1, borderColor: colors.hairline },
  chipOn: { backgroundColor: colors.primary, borderColor: colors.primary },
  row: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  name: { fontSize: 15, fontWeight: '600', color: colors.ink },
  soft: { fontSize: 13, color: colors.inkSoft },
  input: { minHeight: 48, borderWidth: 1, borderColor: colors.hairline, borderRadius: radius.small, padding: 12, fontSize: 16, color: colors.ink },
  result: { flexDirection: 'row', alignItems: 'center', gap: 10, backgroundColor: colors.mint, borderRadius: radius.small, padding: 12 },
});
