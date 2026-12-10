/**
 * Supported languages. Codes are the app's internal uppercase form (IT, EN, SQ, …).
 * Providers receive the lowercase ISO code (it, en, sq) via LanguageCodes on the backend.
 *
 * Source (teacher) languages are limited to what the active STT provider can transcribe;
 * target (student) languages can be any of these — translation + TTS cover them all.
 */
export const LANGUAGES = [
  { code: 'SQ', name: 'Shqip', english: 'Albanian', flag: '🇦🇱', bcp47: 'sq-AL' },
  { code: 'EN', name: 'English', english: 'English', flag: '🇬🇧', bcp47: 'en-US' },
  { code: 'IT', name: 'Italiano', english: 'Italian', flag: '🇮🇹', bcp47: 'it-IT' },
  { code: 'DE', name: 'Deutsch', english: 'German', flag: '🇩🇪', bcp47: 'de-DE' },
  { code: 'FR', name: 'Français', english: 'French', flag: '🇫🇷', bcp47: 'fr-FR' },
  { code: 'ES', name: 'Español', english: 'Spanish', flag: '🇪🇸', bcp47: 'es-ES' },
  { code: 'PT', name: 'Português', english: 'Portuguese', flag: '🇵🇹', bcp47: 'pt-PT' },
  { code: 'NL', name: 'Nederlands', english: 'Dutch', flag: '🇳🇱', bcp47: 'nl-NL' },
  { code: 'EL', name: 'Ελληνικά', english: 'Greek', flag: '🇬🇷', bcp47: 'el-GR' },
  { code: 'RU', name: 'Русский', english: 'Russian', flag: '🇷🇺', bcp47: 'ru-RU' },
  { code: 'UK', name: 'Українська', english: 'Ukrainian', flag: '🇺🇦', bcp47: 'uk-UA' },
  { code: 'PL', name: 'Polski', english: 'Polish', flag: '🇵🇱', bcp47: 'pl-PL' },
  { code: 'CS', name: 'Čeština', english: 'Czech', flag: '🇨🇿', bcp47: 'cs-CZ' },
  { code: 'SK', name: 'Slovenčina', english: 'Slovak', flag: '🇸🇰', bcp47: 'sk-SK' },
  { code: 'SL', name: 'Slovenščina', english: 'Slovenian', flag: '🇸🇮', bcp47: 'sl-SI' },
  { code: 'HR', name: 'Hrvatski', english: 'Croatian', flag: '🇭🇷', bcp47: 'hr-HR' },
  { code: 'SR', name: 'Српски', english: 'Serbian', flag: '🇷🇸', bcp47: 'sr-RS' },
  { code: 'BS', name: 'Bosanski', english: 'Bosnian', flag: '🇧🇦', bcp47: 'bs-BA' },
  { code: 'MK', name: 'Македонски', english: 'Macedonian', flag: '🇲🇰', bcp47: 'mk-MK' },
  { code: 'BG', name: 'Български', english: 'Bulgarian', flag: '🇧🇬', bcp47: 'bg-BG' },
  { code: 'RO', name: 'Română', english: 'Romanian', flag: '🇷🇴', bcp47: 'ro-RO' },
  { code: 'HU', name: 'Magyar', english: 'Hungarian', flag: '🇭🇺', bcp47: 'hu-HU' },
  { code: 'TR', name: 'Türkçe', english: 'Turkish', flag: '🇹🇷', bcp47: 'tr-TR' },
  { code: 'SV', name: 'Svenska', english: 'Swedish', flag: '🇸🇪', bcp47: 'sv-SE' },
  { code: 'NO', name: 'Norsk', english: 'Norwegian', flag: '🇳🇴', bcp47: 'nb-NO' },
  { code: 'DA', name: 'Dansk', english: 'Danish', flag: '🇩🇰', bcp47: 'da-DK' },
  { code: 'FI', name: 'Suomi', english: 'Finnish', flag: '🇫🇮', bcp47: 'fi-FI' },
  { code: 'ET', name: 'Eesti', english: 'Estonian', flag: '🇪🇪', bcp47: 'et-EE' },
  { code: 'LV', name: 'Latviešu', english: 'Latvian', flag: '🇱🇻', bcp47: 'lv-LV' },
  { code: 'LT', name: 'Lietuvių', english: 'Lithuanian', flag: '🇱🇹', bcp47: 'lt-LT' },
  { code: 'CA', name: 'Català', english: 'Catalan', flag: '🇪🇸', bcp47: 'ca-ES' },
  { code: 'AR', name: 'العربية', english: 'Arabic', flag: '🇸🇦', bcp47: 'ar-SA' },
  { code: 'HE', name: 'עברית', english: 'Hebrew', flag: '🇮🇱', bcp47: 'he-IL' },
  { code: 'FA', name: 'فارسی', english: 'Persian', flag: '🇮🇷', bcp47: 'fa-IR' },
  { code: 'HI', name: 'हिन्दी', english: 'Hindi', flag: '🇮🇳', bcp47: 'hi-IN' },
  { code: 'UR', name: 'اردو', english: 'Urdu', flag: '🇵🇰', bcp47: 'ur-PK' },
  { code: 'BN', name: 'বাংলা', english: 'Bengali', flag: '🇧🇩', bcp47: 'bn-BD' },
  { code: 'TA', name: 'தமிழ்', english: 'Tamil', flag: '🇮🇳', bcp47: 'ta-IN' },
  { code: 'ID', name: 'Bahasa Indonesia', english: 'Indonesian', flag: '🇮🇩', bcp47: 'id-ID' },
  { code: 'MS', name: 'Bahasa Melayu', english: 'Malay', flag: '🇲🇾', bcp47: 'ms-MY' },
  { code: 'VI', name: 'Tiếng Việt', english: 'Vietnamese', flag: '🇻🇳', bcp47: 'vi-VN' },
  { code: 'TH', name: 'ไทย', english: 'Thai', flag: '🇹🇭', bcp47: 'th-TH' },
  { code: 'ZH', name: '中文', english: 'Chinese', flag: '🇨🇳', bcp47: 'zh-CN' },
  { code: 'JA', name: '日本語', english: 'Japanese', flag: '🇯🇵', bcp47: 'ja-JP' },
  { code: 'KO', name: '한국어', english: 'Korean', flag: '🇰🇷', bcp47: 'ko-KR' },
  { code: 'SW', name: 'Kiswahili', english: 'Swahili', flag: '🇰🇪', bcp47: 'sw-KE' },
]

const COLORS = ['red', 'blue', 'green', 'purple', 'teal', 'orange', 'indigo', 'pink', 'cyan', 'deep-purple', 'light-green', 'amber']

/** code -> { label, english, flag, short, bcp47, color } for every supported language. */
export const LANGUAGE_META = Object.fromEntries(LANGUAGES.map((l, i) => [l.code, {
  label: l.name,
  english: l.english,
  flag: l.flag,
  short: l.code,
  bcp47: l.bcp47,
  color: COLORS[i % COLORS.length],
}]))

export const ALL_LANGUAGE_CODES = LANGUAGES.map(l => l.code)

export function languageItems(codes = ALL_LANGUAGE_CODES) {
  return codes.map(c => ({ value: c, title: `${LANGUAGE_META[c]?.flag ?? '🌐'} ${LANGUAGE_META[c]?.label ?? c}` }))
}
