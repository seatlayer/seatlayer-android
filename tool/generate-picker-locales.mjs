#!/usr/bin/env node
// Emits the typed picker string surface and the locale catalogue.
//
//   node tool/generate-picker-locales.mjs            # write
//   node tool/generate-picker-locales.mjs --check    # fail if stale
//
// `SeatLayerPickerStrings` is generated rather than hand-written because the
// reference SDK already ships a reviewed default and a reviewed translation for
// every one of these sentences. Writing them again on this side is the same
// words drifting in two places.
//
// Two tables below are the only judgement in this file: which fields take
// arguments (a placeholder is not enough — "Row {row}" is a plain label), and
// which strings this platform's chrome needs that the shared design has no
// token for. Everything else follows from `design/tokens.json`.

import { readFileSync, writeFileSync, readdirSync, unlinkSync } from 'node:fs';
import { join } from 'node:path';
import { loadDesign, pluralFamilies, sha256 } from './picker-design-core.mjs';
import {
  generatedHeader,
  kotlinString,
  screamingSnake,
  sourceDigests,
  validateDesign,
} from './kotlin-emit.mjs';

const OUT_DIR = 'seatlayer-compose/src/main/kotlin/io/seatlayer/android/compose';
const LOCALE_FILE_PREFIX = 'SeatLayerPickerLocaleData';
const LOCALE_GROUPS = 10;
const LINE_LIMIT = 800;

/**
 * The most fields the string class can carry. Every field is a constructor
 * parameter, the JVM allows 255 of them, and Kotlin's default-argument
 * constructor spends some on its receiver, its marker and one bit mask per 32
 * fields.
 */
const FIELD_LIMIT = 245;

/**
 * The strings that came after the string class was nearly full. They live in
 * `SeatLayerPickerMoreStrings`, one parameter of the class, and read through it
 * under their own names. A new string goes here.
 */
const MORE_STRINGS = Object.freeze([
  'accessibilityFiltersActiveOne',
  'accessibilityFiltersActiveOther',
  'accessibleSectionsOne',
  'accessibleSectionsOther',
  'activeFiltersOne',
  'activeFiltersOther',
  'addSeatsOne',
  'addSeatsOther',
  'addTable',
  'addTableFor',
  'addTicketsForOne',
  'addTicketsForOther',
  'aisleSeat',
  'atThisTable',
  'back',
  'backOnline',
  'backToSeatMap',
  'bookWholeArea',
  'bookWord',
  'boothTypeCorner',
  'boothTypeInline',
  'boothTypeIsland',
  'boothTypePeninsula',
  'changeGuests',
  'changeWord',
  'chooseFromList',
  'couldNotReachCheckout',
  'dismissError',
  'entrance',
  'eventEndedTitle',
  'eventEndedToast',
  'fewerSeats',
  'floorWord',
  'free',
  'guestCountOne',
  'guestCountOther',
  'holdLapsedBodyOne',
  'holdLapsedBodyOther',
  'howManyTickets',
  'keepGuests',
  'listLast',
  'listMiddle',
  'listPair',
  'listView',
  'loadingTakingLonger',
  'lookAround',
  'moreSeats',
  'offline',
  'onlyLeftOne',
  'onlyLeftOther',
  'openInteractive3dVenue',
  'perGuestPrice',
  'placeSeat',
  'placeSeats',
  'placesAvailableOne',
  'placesAvailableOther',
  'priceEach',
  'removeSeatsOne',
  'removeSeatsOther',
  'removeTable',
  'resale',
  'resaleHolder',
  'rowSeat',
  'rowSeats',
  'salesCloseHeldOne',
  'salesCloseHeldOther',
  'salesCloseSwitch',
  'salesCloseTap',
  'salesCloseTitle',
  'salesCloseVenue',
  'salesNotOpenCopy',
  'salesNotOpenPill',
  'seatAlone',
  'seatCategories',
  'seatRange',
  'seatsAlone',
  'seatsNotRecoveredOne',
  'seatsNotRecoveredOther',
  'seatsTogether',
  'showSeatsFor',
  'soldTogetherOne',
  'soldTogetherOther',
  'stillHeld',
  'ticketPrices',
  'ticketWord',
  'totalWord',
  'updating',
  'wholeTable',
  'wholeTableNote',
  'yourSeats',
]);

/**
 * Locale strings that name a placeholder differently from the token table, as
 * `locale placeholder -> token placeholder`.
 */
const LOCALE_PLACEHOLDERS = Object.freeze({
  accessNeedWithCount: { '{first}': '{need}', '{second}': '{count}' },
});

/** Fields the chrome calls with arguments, and the token placeholder each fills. */
const SIGNATURES = Object.freeze({
  sightline: [['metres', 'String', '{m}']],
  accessFreeCount: [['count', 'Int', '{count}']],
  accessibleStep: [['index', 'Int', '{index}'], ['total', 'Int', '{total}']],
  accessibleSections: [['count', 'Int', '{count}']],
  accessNeedWithCount: [['need', 'String', '{need}'], ['count', 'Int', '{count}']],
  holdLapsedBody: [['minutes', 'Int', '{n}']],
  seatsNotRecovered: [['count', 'Int', '{n}']],
  chooseMore: [['count', 'Int', '{count}']],
  seatsLeft: [['count', 'Int', '{count}']],
  onlyLeft: [['count', 'Int', '{count}']],
  fromPrice: [['money', 'String', '{price}']],
  continueWithTotal: [['money', 'String', '{money}']],
  moreCount: [['count', 'Int', '{count}']],
  secureMoreAndCheckout: [['count', 'Int', '{count}']],
  peekSecured: [['count', 'Int', '{count}'], ['total', 'String', '{total}']],
  heldFor: [['clock', 'String', '{clock}']],
  addMinutes: [['minutes', 'Int', '{count}']],
  seatsHeldForNeedMoreTime: [['time', 'String', '{time}']],
  seatJustTakenByAnother: [['label', 'String', '{label}']],
  chooseMinMaxGuests: [['minimum', 'Int', '{min}'], ['maximum', 'Int', '{max}']],
  couldNotFindSeatsTogether: [['count', 'Int', '{count}']],
  couldNotRemoveLabel: [['label', 'String', '{label}']],
  labelNoLongerAvailable: [['label', 'String', '{labels}']],
  labelsNoLongerAvailable: [['labels', 'String', '{labels}']],
  maxTicketsForOrder: [['count', 'Int', '{count}']],
  placesAvailable: [['count', 'Int', '{count}']],
  venueMap: [['venue', 'String', '{venue}']],
  seatIdentity: [['parts', 'List<String>', '{parts}']],
  rowSeat: [['row', 'String', '{row}'], ['seat', 'String', '{seat}']],
  rowSeats: [['row', 'String', '{row}'], ['seats', 'String', '{seats}']],
  placeSeat: [['place', 'String', '{place}'], ['seat', 'String', '{seat}']],
  placeSeats: [['place', 'String', '{place}'], ['seats', 'String', '{seats}']],
  seatAlone: [['seat', 'String', '{seat}']],
  seatsAlone: [['seats', 'String', '{seats}']],
  seatRange: [['from', 'String', '{from}'], ['to', 'String', '{to}']],
  listPair: [['first', 'String', '{first}'], ['second', 'String', '{second}']],
  listMiddle: [['first', 'String', '{first}'], ['second', 'String', '{second}']],
  listLast: [['first', 'String', '{first}'], ['second', 'String', '{second}']],
  priceEach: [['price', 'String', '{price}']],
  perGuestPrice: [['price', 'String', '{price}']],
  addTableFor: [['count', 'Int', '{count}']],
  atThisTable: [['minimum', 'Int', '{min}'], ['maximum', 'Int', '{max}']],
  wholeTableNote: [['guests', 'String', '{guests}']],
  keepGuests: [['guests', 'String', '{guests}']],
  changeGuests: [['guests', 'String', '{guests}']],
});

/** Plural families that take more than the count, and what each argument fills. */
const PLURAL_SIGNATURES = Object.freeze({
  addTicketsFor: [['count', 'Int', '{count}'], ['price', 'String', '{price}']],
});

/** The wire keys of the twelve accommodations, and the token naming each one. */
const ACCESS_NEEDS = Object.freeze({
  wheelchair: 'accessWheelchair',
  companion: 'accessCompanion',
  'semi-ambulatory': 'accessSemiAmbulatory',
  'designated-aisle': 'accessDesignatedAisle',
  'step-free': 'accessStepFree',
  hearing: 'accessHearing',
  cart: 'accessCart',
  'sign-language': 'accessSignLanguage',
  'low-vision': 'accessLowVision',
  'sensory-friendly': 'accessSensoryFriendly',
  'plus-size': 'accessPlusSize',
  'lift-armrest': 'accessLiftArmrest',
});

/** The wire keys of the kinds of booth, and the token naming each one. */
const BOOTH_TYPES = Object.freeze({
  inline: 'boothTypeInline',
  corner: 'boothTypeCorner',
  peninsula: 'boothTypePeninsula',
  island: 'boothTypeIsland',
});

/** Chrome this platform draws that the shared design has no token for. */
const PLATFORM_EXTRAS = Object.freeze({
  actionFailed: 'That action could not be completed.',
  confirm: 'Confirm',
  dismiss: 'Dismiss',
  floors: 'Floors',
  from: 'From',
  generatedSeatView: 'Generated preview',
  preview: 'Preview',
  prices: 'Prices',
  quantity: 'Quantity',
  realSeatView: 'Real view',
  seatView: 'Seat view',
  sections: 'Sections',
  tickets: 'tickets',
  timeRemaining: 'Time remaining',
  total: 'Total',
});

/**
 * The `xOne`/`xOther` families the shared walker found, as `base -> {one,
 * other, base}` where `base` is the bare key only when the table also carries
 * it. A bare key that a pair shadows is the `other` wording repeated, so it
 * becomes the plural function rather than a field of its own.
 *
 * @param {Record<string, string>} strings
 */
function pluralPairs(strings) {
  const present = new Set(Object.keys(strings));
  const pairs = new Map();
  for (const family of pluralFamilies({ strings })) {
    const { one, other } = family.forms;
    if (!one || !other) continue;
    pairs.set(family.base, { one, other, base: present.has(family.base) ? family.base : null });
  }
  return pairs;
}

/** @param {Record<string, string>} strings */
function plan(strings) {
  const keys = Object.keys(strings);
  const pairs = pluralPairs(strings);
  const more = new Set(MORE_STRINGS);
  for (const name of more) {
    if (!Object.hasOwn(strings, name)) throw new Error(`MORE_STRINGS names an unknown ${name}.`);
  }
  // A bare key was a field before its pair arrived, and a host may word it.
  const shadowedBases = new Set(
    [...pairs.values()]
      .filter((pair) => pair.base !== null && !more.has(pair.one))
      .map((pair) => pair.base),
  );
  const accommodations = new Set(Object.values(ACCESS_NEEDS));

  /** @type {Array<{name: string, token: string | null, literal: string}>} */
  const fields = [];
  for (const key of keys.sort()) {
    if (shadowedBases.has(key) || accommodations.has(key) || more.has(key)) continue;
    fields.push({ name: key, token: screamingSnake(key), literal: '' });
  }
  for (const [name, value] of Object.entries(PLATFORM_EXTRAS)) {
    if (Object.hasOwn(strings, name)) {
      throw new Error(`${name} is a design token; remove it from PLATFORM_EXTRAS.`);
    }
    fields.push({ name, token: null, literal: kotlinString(value) });
  }
  fields.sort((left, right) => (left.name < right.name ? -1 : left.name > right.name ? 1 : 0));

  const names = new Set(fields.map((field) => field.name));
  for (const [name, parameters] of Object.entries(SIGNATURES)) {
    if (!names.has(name) && !more.has(name)) {
      throw new Error(`SIGNATURES names an unknown field ${name}.`);
    }
    for (const [, , placeholder] of parameters) {
      if (!strings[name].includes(placeholder)) {
        throw new Error(`strings.${name} does not carry ${placeholder}.`);
      }
    }
  }
  for (const [base, pair] of pairs) {
    if (more.has(pair.one) && more.has(pair.other)) continue;
    if (!names.has(pair.one) || !names.has(pair.other)) {
      throw new Error(`plural ${base} lost one of its halves.`);
    }
  }
  // `languageTag`, `accessNeeds` and `more` are fields too.
  if (fields.length + 3 > FIELD_LIMIT) {
    throw new Error(
      `the string class would carry ${fields.length + 3} fields, over the ${FIELD_LIMIT} a ` +
        'constructor can take.',
    );
  }
  for (const [wire, token] of Object.entries(ACCESS_NEEDS)) {
    if (!Object.hasOwn(strings, token)) throw new Error(`tokens.json has no strings.${token}.`);
    if (wire.length === 0) throw new Error('an accommodation wire key must not be empty.');
  }
  for (const token of Object.values(BOOTH_TYPES)) {
    if (!more.has(token)) throw new Error(`MORE_STRINGS has no ${token}.`);
  }
  return { fields, pairs, more: [...more].sort() };
}

/** @param {string} name @param {Array<[string, string, string]>} parameters @param {boolean} plural */
function functionSource(name, parameters, plural) {
  const signature = parameters.map(([parameter, type]) => `${parameter}: ${type}`).join(', ');
  const pattern = plural ? `(if (count == 1) ${name}One else ${name}Other)` : name;
  const replacements = parameters
    .map(([parameter, type, placeholder]) => {
      const value = type === 'List<String>'
        ? `${parameter}.joinToString(separator = " \\u00b7 ")`
        : type === 'String'
          ? parameter
          : `${parameter}.toString()`;
      return `\n        .replace(${kotlinString(placeholder)}, ${value})`;
    })
    .join('');
  return `    public fun ${name}(${signature}): String = ${pattern}${replacements}`;
}

/**
 * One sentence that used to serve every count and now has a form for one.
 *
 * @param {string} name @param {string} parameter @param {string} placeholder
 */
function grownPluralSource(name, parameter, placeholder) {
  return [
    `    public fun ${name}(${parameter}: Int): String {`,
    "        // A host's own wording of the sentence for every count still stands.",
    `        val own = ${name}.takeIf { it != SeatLayerStringTokens.${screamingSnake(name)} }`,
    '        val pattern = own',
    `            ?: if (${parameter} == 1) more.${name}One else more.${name}Other`,
    '        return pattern',
    ...[...new Set([placeholder, '{count}'])].map(
      (mark) => `            .replace(${kotlinString(mark)}, ${parameter}.toString())`,
    ),
    '    }',
  ].join('\n');
}

/** The string field a locale key fills: `x.one` is `xOne`, `x.other` is `xOther`. */
function fieldFor(key) {
  if (key.startsWith('boothTypes.')) return BOOTH_TYPES[key.slice('boothTypes.'.length)] ?? key;
  if (key.endsWith('.one')) return `${key.slice(0, -'.one'.length)}One`;
  if (key.endsWith('.other')) return `${key.slice(0, -'.other'.length)}Other`;
  return key;
}

/** @param {string} value */
const placeholders = (value) => [...new Set(value.match(/\{\w+\}/g) ?? [])].sort().join(' ');

/**
 * The locale dictionaries cut down to what the string class reads, with every
 * placeholder under the name its function replaces. The shared table also
 * carries strings other SDKs draw and plural forms this one does not choose
 * between.
 *
 * @param {ReturnType<typeof loadDesign>} design
 * @param {ReturnType<typeof plan>} planned
 */
function readableLocales(design, planned) {
  const { strings } = design.tokens;
  const names = new Set([...planned.fields.map((field) => field.name), ...planned.more]);
  const reads = (key) =>
    names.has(fieldFor(key)) || key.startsWith('accessNeeds.') || key === 'continueWord';
  return Object.fromEntries(
    Object.entries(design.locales.strings).map(([tag, dictionary]) => [
      tag,
      Object.fromEntries(
        Object.entries(dictionary).filter(([key]) => reads(key)).map(([key, value]) => {
          const renamed = Object.entries(LOCALE_PLACEHOLDERS[key] ?? {})
            .reduce((text, [from, to]) => text.replaceAll(from, to), value);
          const token = strings[fieldFor(key)];
          if (token !== undefined && placeholders(token) !== placeholders(renamed)) {
            throw new Error(`locale string ${tag}.${key} does not fill ${placeholders(token)}.`);
          }
          return [key, renamed];
        }),
      ),
    ]),
  );
}

/** @param {ReturnType<typeof loadDesign>} design */
function renderStrings(design, planned) {
  const { fields, pairs, more } = planned;
  const later = new Set(more);
  const lines = [];
  lines.push(generatedHeader({
    generator: 'generate-picker-locales.mjs',
    sha256: sourceDigests(design, sha256),
  }));
  lines.push('import androidx.compose.runtime.Immutable');
  lines.push('import java.util.Locale');
  lines.push('');
  lines.push('/**');
  lines.push(' * Every buyer-facing string the native picker chrome draws.');
  lines.push(' *');
  lines.push(' * The map itself is localized by the runtime; this covers the native chrome');
  lines.push(' * around it. Every entry has an English default, so a host that overrides');
  lines.push(' * nothing still gets a complete interface, and [localized] starts from the');
  lines.push(" * runtime's own wording so the drawn map and the chrome agree.");
  lines.push(' */');
  lines.push('@Immutable');
  lines.push('@Suppress("LargeClass")');
  lines.push('public data class SeatLayerPickerStrings(');
  lines.push('    val languageTag: String = "en",');
  for (const field of fields) {
    const value = field.token === null
      ? field.literal
      : `SeatLayerStringTokens.${field.token}`;
    lines.push(`    val ${field.name}: String = ${value},`);
  }
  lines.push('    val accessNeeds: Map<String, String> = defaultAccessNeeds,');
  lines.push('    val more: SeatLayerPickerMoreStrings = SeatLayerPickerMoreStrings(),');
  lines.push(') {');
  for (const name of more) {
    lines.push(`    public val ${name}: String get() = more.${name}`);
  }
  lines.push('');
  for (const [name, parameters] of Object.entries(SIGNATURES).sort()) {
    lines.push(
      later.has(`${name}One`)
        ? grownPluralSource(name, parameters[0][0], parameters[0][2])
        : functionSource(name, parameters, false),
    );
    lines.push('');
  }
  for (const base of [...pairs.keys()].sort()) {
    if (Object.hasOwn(SIGNATURES, base)) continue;
    const parameters = PLURAL_SIGNATURES[base] ?? [['count', 'Int', '{count}']];
    lines.push(functionSource(base, parameters, true));
    lines.push('');
  }
  lines.push('    /** The translated name of one accommodation, or its wire key. */');
  lines.push('    public fun accessNeed(key: String): String = accessNeeds[key] ?: key');
  lines.push('');
  lines.push('    /** The translated name of a kind of booth, or null for a kind without one. */');
  lines.push('    public fun boothType(key: String): String? = when (key) {');
  for (const [wire, token] of Object.entries(BOOTH_TYPES)) {
    lines.push(`        ${kotlinString(wire)} -> ${token}`);
  }
  lines.push('        else -> null');
  lines.push('    }');
  lines.push('');
  lines.push('    public companion object {');
  lines.push('        /** The English name of every accommodation the runtime reports. */');
  lines.push('        @JvmStatic');
  lines.push('        public val defaultAccessNeeds: Map<String, String> = mapOf(');
  for (const [wire, token] of Object.entries(ACCESS_NEEDS)) {
    lines.push(`            ${kotlinString(wire)} to SeatLayerStringTokens.${screamingSnake(token)},`);
  }
  lines.push('        )');
  lines.push('');
  lines.push('        @JvmStatic');
  lines.push('        public val supportedLanguageTags: Set<String>');
  lines.push('            get() = SeatLayerPickerLocaleData.dictionaries.keys');
  lines.push('');
  lines.push('        /** Resolves an exact tag, then its base language, then English. */');
  lines.push('        @JvmStatic');
  lines.push('        @JvmOverloads');
  lines.push('        public fun localized(');
  lines.push('            languageTag: String = Locale.getDefault().toLanguageTag(),');
  lines.push('            overrides: Map<String, String> = emptyMap(),');
  lines.push('        ): SeatLayerPickerStrings {');
  lines.push('            val tag = resolveLanguageTag(languageTag)');
  lines.push('            val dictionary = SeatLayerPickerLocaleData.dictionaries.getValue(tag) +');
  lines.push('                overrides.filterValues(String::isNotEmpty)');
  lines.push('            return localizedPickerStrings(tag, dictionary)');
  lines.push('        }');
  lines.push('');
  lines.push('        private fun resolveLanguageTag(requested: String): String {');
  lines.push('            val normalized = requested.trim().replace(\'_\', \'-\')');
  lines.push('            SeatLayerPickerLocaleData.dictionaries.keys.firstOrNull {');
  lines.push('                it.equals(normalized, ignoreCase = true)');
  lines.push('            }?.let { return it }');
  lines.push('            val locale = Locale.forLanguageTag(normalized)');
  lines.push('            if (locale.language == "zh") {');
  lines.push('                val traditional = locale.script.equals("Hant", ignoreCase = true) ||');
  lines.push('                    locale.country.uppercase(Locale.ROOT) in setOf("TW", "HK", "MO")');
  lines.push('                return if (traditional) "zh-Hant" else "zh-Hans"');
  lines.push('            }');
  lines.push('            return locale.language.takeIf(');
  lines.push('                SeatLayerPickerLocaleData.dictionaries::containsKey,');
  lines.push('            ) ?: "en"');
  lines.push('        }');
  lines.push('    }');
  lines.push('}');
  lines.push('');
  return lines.join('\n');
}

/**
 * The strings of one language, read out of its dictionary.
 *
 * @param {ReturnType<typeof loadDesign>} design @param {ReturnType<typeof plan>} planned
 */
function renderLocalized(design, planned) {
  const { fields, more } = planned;
  const later = new Set(more);
  const lines = [];
  lines.push(generatedHeader({
    generator: 'generate-picker-locales.mjs',
    sha256: sourceDigests(design, sha256),
  }));
  lines.push('/** The strings of [tag], with English where its [dictionary] has no words. */');
  lines.push('internal fun localizedPickerStrings(');
  lines.push('    tag: String,');
  lines.push('    dictionary: Map<String, String>,');
  lines.push('): SeatLayerPickerStrings {');
  lines.push('    val defaults = SeatLayerPickerStrings(languageTag = tag)');
  lines.push('    fun text(key: String, fallback: String): String = dictionary[key] ?: fallback');
  lines.push('    return defaults.copy(');
  const localeKeys = new Set(Object.keys(design.locales.strings.en));
  const names = new Set(fields.map((field) => field.name));
  const localized = [];
  const localizedLater = [];
  for (const key of [...localeKeys].sort()) {
    if (key.startsWith('accessNeeds.')) continue;
    const field = fieldFor(key);
    if (!names.has(field) && !later.has(field)) continue;
    localized.push(field);
    // A language with one plural form says `x.other` for one as well.
    const other = `${key.slice(0, -'.one'.length)}.other`;
    const fallback = key.endsWith('.one') && localeKeys.has(other)
      ? `text(${kotlinString(other)}, defaults.${field})`
      : `defaults.${field}`;
    if (later.has(field)) {
      localizedLater.push(
        `            ${field} = text(${kotlinString(key)}, ${fallback}),`,
      );
      continue;
    }
    lines.push(`        ${field} = text(${kotlinString(key)}, ${fallback}),`);
  }
  if (names.has('continueWithTotal')) {
    lines.push('        continueWithTotal = text("continueWord", defaults.continueWord)');
    lines.push('            .let { word -> "$word \\u00b7 {money}" },');
  }
  lines.push('        accessNeeds = defaults.accessNeeds.mapValues { (key, name) ->');
  lines.push('            text("accessNeeds.$key", name)');
  lines.push('        },');
  lines.push('        more = defaults.more.copy(');
  lines.push(...localizedLater);
  lines.push('        ),');
  lines.push('    )');
  lines.push('}');
  lines.push('');
  return { source: lines.join('\n'), localized };
}

/** @param {ReturnType<typeof loadDesign>} design @param {ReturnType<typeof plan>} planned */
function renderMoreStrings(design, planned) {
  return [
    generatedHeader({
      generator: 'generate-picker-locales.mjs',
      sha256: sourceDigests(design, sha256),
    }),
    'import androidx.compose.runtime.Immutable',
    '',
    '/**',
    ' * The rest of [SeatLayerPickerStrings]: a constructor cannot take them all.',
    ' *',
    ' * Read them on the strings themselves (`strings.offline`). To word one of them,',
    ' * copy both: `strings.copy(more = strings.more.copy(offline = "No network"))`.',
    ' */',
    '@Immutable',
    'public data class SeatLayerPickerMoreStrings(',
    ...planned.more.map(
      (name) => `    val ${name}: String = SeatLayerStringTokens.${screamingSnake(name)},`,
    ),
    ')',
    '',
  ].join('\n');
}

/**
 * @param {ReturnType<typeof loadDesign>} design
 * @param {ReturnType<typeof readableLocales>} locales
 */
function renderLocales(design, locales) {
  const header = generatedHeader({
    generator: 'generate-picker-locales.mjs',
    sha256: sourceDigests(design, sha256),
  });
  const tags = Object.keys(locales).sort();
  const size = Math.ceil(tags.length / LOCALE_GROUPS);
  /** @type {Record<string, string>} */
  const files = {};
  const objects = [];
  for (let group = 0; group * size < tags.length; group += 1) {
    const suffix = String.fromCharCode('A'.charCodeAt(0) + group);
    const name = `${LOCALE_FILE_PREFIX}${suffix}`;
    objects.push(name);
    const lines = [header, `internal object ${name} {`];
    lines.push('    internal val entries: Map<String, Map<String, String>> = mapOf(');
    for (const tag of tags.slice(group * size, (group + 1) * size)) {
      lines.push(`        ${kotlinString(tag)} to mapOf(`);
      const dictionary = Object.entries(locales[tag]).sort(([l], [r]) => (l < r ? -1 : 1));
      for (let index = 0; index < dictionary.length; index += 2) {
        lines.push(
          `            ${dictionary
            .slice(index, index + 2)
            .map(([key, value]) => `${kotlinString(key)} to ${kotlinString(value)},`)
            .join(' ')}`,
        );
      }
      lines.push('        ),');
    }
    lines.push('    )');
    lines.push('}');
    lines.push('');
    files[`${name}.g.kt`] = lines.join('\n');
  }
  files[`${LOCALE_FILE_PREFIX}.g.kt`] = [
    header,
    '/** Every locale the runtime translates, keyed by its own dictionary name. */',
    `internal object ${LOCALE_FILE_PREFIX} {`,
    '    internal val dictionaries: Map<String, Map<String, String>> =',
    `        ${objects.map((name) => `${name}.entries`).join(' +\n            ')}`,
    '}',
    '',
  ].join('\n');
  return files;
}

function main() {
  const check = process.argv.includes('--check');
  const design = loadDesign('.');
  validateDesign(design.tokens, design.locales);
  const planned = plan(design.tokens.strings);
  const strings = renderLocalized(design, planned);
  const files = {
    'SeatLayerPickerStrings.g.kt': renderStrings(design, planned),
    'SeatLayerPickerLocalizedStrings.g.kt': strings.source,
    'SeatLayerPickerMoreStrings.g.kt': renderMoreStrings(design, planned),
    ...renderLocales(design, readableLocales(design, planned)),
  };
  const stale = [];
  for (const [name, contents] of Object.entries(files)) {
    const path = join(OUT_DIR, name);
    const lines = contents.split('\n').length;
    if (lines > LINE_LIMIT) {
      throw new Error(`${name} would be ${lines} lines, over the ${LINE_LIMIT}-line limit.`);
    }
    const current = (() => {
      try {
        return readFileSync(path, 'utf8');
      } catch {
        return null;
      }
    })();
    if (current === contents) continue;
    stale.push(name);
    if (!check) writeFileSync(path, contents);
  }
  // A locale group that shrank away leaves a file nothing reads and every
  // reader still believes.
  for (const orphan of readdirSync(OUT_DIR)) {
    if (!/^SeatLayerPickerLocaleData[A-Z]?\.g\.kt$/.test(orphan)) continue;
    if (Object.hasOwn(files, orphan)) continue;
    stale.push(orphan);
    if (!check) unlinkSync(join(OUT_DIR, orphan));
  }
  if (check && stale.length > 0) {
    process.stderr.write(
      `stale generated string sources: ${stale.join(', ')}\n` +
        'Run `node tool/generate-picker-locales.mjs`.\n',
    );
    process.exitCode = 1;
    return;
  }
  process.stdout.write(
    check
      ? `${Object.keys(files).length} generated string sources are up to date\n`
      : `wrote ${Object.keys(files).length} files (${stale.length} changed), ` +
        `${planned.fields.length + 3} fields, ${strings.localized.length} localized\n`,
  );
}

main();
