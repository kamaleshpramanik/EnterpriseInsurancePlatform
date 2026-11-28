from django.test import TestCase, Client
from django.urls import reverse
from .models import PremiumRule
import json

class PremiumCalculationTest(TestCase):
    def setUp(self):
        PremiumRule.objects.update_or_create(product_code='AUTO', defaults={"base_rate": 0.05, "tax_percent": 5.0})
        self.client = Client()

    def test_calculate_premium_success(self):
        payload = {
            "product_code": "AUTO",
            "coverage_amount": 10000
        }
        response = self.client.post(reverse('calculate_premium'), data=json.dumps(payload), content_type='application/json')
        self.assertEqual(response.status_code, 200)
        data = response.json()
        # base = 10000 * 0.05 = 500
        # tax = 500 * 0.05 = 25
        # total = 525
        self.assertAlmostEqual(data['base_premium'], 500.00)
        self.assertAlmostEqual(data['tax'], 25.00)
        self.assertAlmostEqual(data['total_premium'], 525.00)
