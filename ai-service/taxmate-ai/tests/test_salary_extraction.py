"""Exercise the pure extraction functions without initializing PaddleOCR models."""
import ast
import re
import unittest
from pathlib import Path

source = Path(__file__).resolve().parents[1] / 'main.py'
tree = ast.parse(source.read_text())
functions = [node for node in tree.body if isinstance(node, ast.FunctionDef) and node.name in {'find_amount', 'extract_salary_fields'}]
namespace = {'re': re}
exec(compile(ast.Module(body=functions, type_ignores=[]), str(source), 'exec'), namespace)
extract = namespace['extract_salary_fields']

class SalaryExtractionTests(unittest.TestCase):
    def test_net_and_basic_are_never_assigned_to_gross(self):
        fields = extract('Basic Salary: 40,000\nNet Pay: 50,000')
        self.assertIsNone(fields['grossSalary'])
        self.assertEqual(fields['basicSalary'], 40000)
        self.assertEqual(fields['netSalary'], 50000)

    def test_conflicting_gross_amounts_are_ambiguous(self):
        self.assertIsNone(extract('Gross Salary: 10000\nGross Pay: 20000')['grossSalary'])

    def test_separate_labeled_amounts(self):
        fields = extract('Gross Salary: Rs. 80,000\nBasic Pay: 40,000\nNet Salary: 60,000')
        self.assertEqual((fields['grossSalary'], fields['basicSalary'], fields['netSalary']), (80000, 40000, 60000))

if __name__ == '__main__':
    unittest.main()
