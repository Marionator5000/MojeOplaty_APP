import hashlib
import pathlib
import tempfile
import unittest

from latest_json import latest, nazwa_wersji


class TestLatestJson(unittest.TestCase):
    def test_nazwa_wersji(self):
        self.assertEqual([nazwa_wersji(n) for n in (1, 99, 1000, 12034)], ["0.001", "0.099", "1.000", "12.034"])

    def test_suma_i_adres_pasuja_do_pliku(self):
        with tempfile.TemporaryDirectory() as k:
            apk = pathlib.Path(k, "moje-oplaty-0.002.apk")
            apk.write_bytes(b"abc")
            d = latest(apk, 2, " opis \n")
        self.assertEqual(d["sha256"], hashlib.sha256(b"abc").hexdigest())
        self.assertEqual(d["url"], "https://github.com/Marionator5000/MojeOplaty_APP/releases/download/v0.002/moje-oplaty-0.002.apk")
        self.assertEqual((d["versionCode"], d["versionName"], d["zmiany"]), (2, "0.002", "opis"))

    def test_odrzuca_zle_dane(self):
        with tempfile.TemporaryDirectory() as k:
            apk = pathlib.Path(k, "a.apk")
            apk.write_bytes(b"")
            self.assertRaises(ValueError, latest, apk, 0, "opis")
            self.assertRaises(ValueError, latest, apk, 1, "  ")


if __name__ == "__main__":
    unittest.main()
