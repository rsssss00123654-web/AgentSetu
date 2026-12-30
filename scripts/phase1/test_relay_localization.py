from pathlib import Path
import re
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2] / 'phase1/overlay/app/src/main'
class RelayLocalizationTest(unittest.TestCase):
    def test_hindi_safety_strings_have_same_names_and_format_slots(self):
        def values(locale):
            return {e.get('name'):e.text for e in ET.parse(ROOT/'res'/locale/'relay_safety.xml').getroot()}
        english, hindi = values('values'), values('values-hi')
        self.assertEqual(english.keys(), hindi.keys())
        screen = (ROOT/'java/com/phoneuse/coding/AutomaticRelayScreen.kt').read_text()
        for key, value in english.items():
            self.assertIn('R.string.'+key, screen)
            if key != "agentsetu_relay_role_route":
                self.assertNotEqual(value, hindi[key])
            self.assertEqual(sorted(re.findall(r'%\d+\$[ds]',value)), sorted(re.findall(r'%\d+\$[ds]',hindi[key])))
        self.assertLess(screen.index('R.string.agentsetu_relay_stop)'),screen.index('verticalScroll(rememberScrollState())'))

    def test_status_ids_are_resolved_in_current_composition(self):
        screen = (ROOT/'java/com/phoneuse/coding/AutomaticRelayScreen.kt').read_text()
        self.assertNotIn('context.getString(', screen)
        self.assertIn('mutableStateOf<Int?>(null)', screen)
        self.assertIn('Text(stringResource(messageRes))', screen)
