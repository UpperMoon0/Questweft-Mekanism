"""Check each advertised task ID against the corresponding English editor labels."""
from pathlib import Path
import re
import unittest


ROOT = Path(__file__).resolve().parents[1]
DOCS = (ROOT / "docs/COMPATIBILITY.md").read_text(encoding="utf-8")
VERSIONS = ("forge-1.12.2", "forge-1.16.5", "forge-1.20.1", "neoforge-1.21.1")


class TaskMatrix(unittest.TestCase):
    def test_advertised_editor_tasks(self):
        for column, module in enumerate(VERSIONS, start=1):
            with self.subTest(module=module):
                names = []
                for row in DOCS.splitlines():
                    if not row.startswith("| `"):
                        continue
                    cells = [cell.strip() for cell in row.strip("|").split("|")]
                    self.assertEqual(len(cells), len(VERSIONS) + 1)
                    if cells[column] != "—":
                        names.extend(re.findall(r"`(\w+)`", cells[0]))
                self.assertEqual(len(names), len(set(names)))
                path = ROOT / module / "src/main/resources/assets/questweft_mekanism/lang"
                language, = path.glob("en_us.*")
                keys = re.findall(r"ftbquests\.task\.questweft_mekanism\.(\w+)",
                                  language.read_text(encoding="utf-8"))
                self.assertCountEqual(names, keys)
                version = module.split("-")[1]
                summary, = [line for line in DOCS.splitlines() if line.startswith(f"| [{version}]")]
                self.assertEqual(len(names), int(summary.split("|")[-2]))


if __name__ == "__main__":
    unittest.main()
