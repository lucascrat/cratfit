/** Cores do FitCrat (as mesmas do app Android): fundo branco, verde como cor de ação. */
export const colors = {
  primary: '#16A34A',      // botões, ícones ativos, destaques
  primaryDeep: '#0B3D1E',  // texto sobre fundos verdes claros
  primarySoft: '#DDF7E6',  // fundos verdes suaves
  mint: '#F2F8F4',         // cartões
  ink: '#14231A',          // texto principal
  inkSoft: '#5C6F63',      // texto secundário
  hairline: '#D6E5DB',     // bordas finas
  gold: '#FFB400',
  error: '#D92D20',
  white: '#FFFFFF',
};

export const radius = { small: 12, medium: 20, large: 28 };

/** Fotos de apoio (Unsplash, as mesmas do app Android). */
const u = (id: string, w = 900) => `https://images.unsplash.com/photo-${id}?w=${w}&q=75&auto=format&fit=crop`;
export const photos = {
  runner: u('1538805060514-97d9cc17730c'),
  coach: u('1571019614242-c5c5dee9f50b'),
  gym: u('1534438327276-14e5300c3a48'),
  food: u('1490645935967-10de6ba17061'),
  shoes: u('1549060279-7e168fcee0c2'),
};
