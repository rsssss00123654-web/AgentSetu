from pathlib import Path
import re
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2] / 'phase1/overlay/app/src/main'
class RelayLocalizationTest(unittest.TestCase):
    def test_all_supported_safety_locales_have_same_names_and_format_slots(self):
        def values(locale):
            return {e.get('name'):e.text for e in ET.parse(ROOT/'res'/locale/'relay_safety.xml').getroot()}
        english = values('values')
        locales = {lang: values('values-' + lang) for lang in ('hi', 'ar', 'ko')}
        for localized in locales.values():
            self.assertEqual(english.keys(), localized.keys())
        screen = (ROOT/'java/com/phoneuse/coding/AutomaticRelayScreen.kt').read_text()
        for key, value in english.items():
            self.assertIn('R.string.'+key, screen)
            for language, localized in locales.items():
                with self.subTest(language=language, key=key):
                    if key != "agentsetu_relay_role_route":
                        self.assertNotEqual(value, localized[key])
                    self.assertEqual(sorted(re.findall(r'%\d+\$[ds]',value)), sorted(re.findall(r'%\d+\$[ds]',localized[key])))
        self.assertLess(screen.index('R.string.agentsetu_relay_stop)'),screen.index('verticalScroll(rememberScrollState())'))

    def test_status_ids_are_resolved_in_current_composition(self):
        screen = (ROOT/'java/com/phoneuse/coding/AutomaticRelayScreen.kt').read_text()
        self.assertNotIn('context.getString(', screen)
        self.assertIn('mutableStateOf<Int?>(null)', screen)
        self.assertIn('Text(stringResource(messageRes))', screen)


    def test_execution_route_resources_cover_every_locale(self):
        def values(locale):
            return {e.get('name'): e.text for e in ET.parse(ROOT/'res'/locale/'execution_mode.xml').getroot()}
        english = values('values')
        screen = (ROOT/'java/com/phoneuse/coding/ExecutionModeScreen.kt').read_text()
        self.assertEqual(len(english), 35)
        self.assertNotRegex(screen, r'Text\("')
        self.assertIn('Modifier.selectableGroup()', screen)
        for locale in ('values-hi', 'values-ar', 'values-ko'):
            localized = values(locale)
            self.assertEqual(english.keys(), localized.keys())
            for key, value in english.items():
                self.assertIn('R.string.'+key, screen)
                self.assertEqual(re.findall(r'%\d+\$[ds]',value), re.findall(r'%\d+\$[ds]', localized[key]))


    def test_typed_routing_readiness_and_modes_localized(self):
        screen_dir = ROOT/'java/com/phoneuse/coding'
        renderer = (screen_dir/'RoutingUiResources.kt').read_text()
        def values(locale):
            return {e.get('name'):e.text for e in ET.parse(ROOT/'res'/locale/'routing_readiness.xml').getroot()}
        english = values("values")
        self.assertEqual(len(english), 16)
        for locale in ("values-hi", "values-ar", "values-ko"):
            local = values(locale)
            self.assertEqual(local.keys(), english.keys())
            for key, value in english.items():
                self.assertIn("R.string."+key, renderer)
                self.assertEqual(re.findall(r'%\d+\$[ds]', value), re.findall(r'%\d+\$[ds]', local[key]))
        for name in ("AutomaticRelayScreen.kt", "DirectAdvisoryScreen.kt", "MobileTestChat.kt"):
            self.assertIn("it.localizedMessage()", (screen_dir/name).read_text())
        self.assertNotIn("message = \"", (screen_dir/"ProviderSettingsScreen.kt").read_text())

    def test_provider_safety_and_health_resources_match_in_all_locales(self):
        screen = (ROOT/'java/com/phoneuse/coding/ProviderSettingsScreen.kt').read_text()
        for filename in ("provider_safety.xml", "provider_health.xml", "provider_detail.xml"):
            def values(locale):
                return {e.get('name'):e.text for e in ET.parse(ROOT/'res'/locale/filename).getroot()}
            english = values("values")
            self.assertGreaterEqual(len(english), 19)
            for locale in ("values-hi", "values-ar", "values-ko"):
                localized = values(locale)
                self.assertEqual(localized.keys(), english.keys())
                for key, value in english.items():
                    self.assertIn("R.string."+key, screen)
                    self.assertEqual(re.findall(r'%\d+\$[ds]', value), re.findall(r'%\d+\$[ds]', localized[key]))
