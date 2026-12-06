import hashlib
import json
import time
from datetime import date
from decimal import Decimal

import jwt
from django.conf import settings
from django.core.cache import cache
from django.db import connection
from django.test import Client, TestCase, override_settings
from django.urls import reverse

from .models import AgeBand, PremiumRule
from .rating import RatingError, age_on, quote


def _post(client, payload):
    return client.post(reverse('calculate_premium'), data=json.dumps(payload), content_type='application/json')


class PremiumCalculationTest(TestCase):
    def setUp(self):
        PremiumRule.objects.update_or_create(product_code='AUTO', defaults={
            'base_rate': Decimal('0.05'), 'tax_percent': Decimal('5'), 'min_premium': Decimal('0'),
            'ncd_percent_per_year': Decimal('10'), 'max_ncd_percent': Decimal('30')})
        self.client = Client()

    def test_calculate_premium_success(self):
        response = _post(self.client, {'product_code': 'AUTO', 'coverage_amount': 10000})
        self.assertEqual(response.status_code, 200)
        data = response.json()
        # base = 10000 * 0.05 = 500; tax = 500 * 5% = 25; total = 525
        self.assertAlmostEqual(data['base_premium'], 500.00)
        self.assertAlmostEqual(data['tax'], 25.00)
        self.assertAlmostEqual(data['total_premium'], 525.00)

    def test_unknown_product_is_rejected(self):
        self.assertEqual(_post(self.client, {'product_code': 'BOAT', 'coverage_amount': 1000}).status_code, 400)

    def test_policy_dates_set_the_term(self):
        data = _post(self.client, {'product_code': 'AUTO', 'coverage_amount': 10000,
                                   'effective_date': '2026-01-01', 'expiry_date': '2026-06-30'}).json()
        self.assertEqual(data['term_days'], 181)
        self.assertAlmostEqual(data['base_premium'], 247.95)  # 500 * 181/365


class RatingEngineTest(TestCase):
    def setUp(self):
        self.rule, _ = PremiumRule.objects.update_or_create(product_code='LIFE', defaults={
            'base_rate': Decimal('0.0025'), 'tax_percent': Decimal('18'), 'min_premium': Decimal('3000'),
            'ncd_percent_per_year': Decimal('0'), 'max_ncd_percent': Decimal('0')})
        self.rule.age_bands.all().delete()
        AgeBand.objects.create(rule=self.rule, min_age=18, max_age=30, multiplier=Decimal('0.8'))
        AgeBand.objects.create(rule=self.rule, min_age=46, max_age=60, multiplier=Decimal('1.6'))

    def test_age_on(self):
        self.assertEqual(age_on(date(1990, 6, 15), date(2026, 6, 14)), 35)
        self.assertEqual(age_on(date(1990, 6, 15), date(2026, 6, 15)), 36)

    def test_age_band_multiplier(self):
        q = quote('LIFE', Decimal('10000000'), date_of_birth=date(1975, 1, 1), on=date(2026, 1, 1))
        self.assertEqual(q.age, 51)
        self.assertEqual(q.age_factor, Decimal('1.6'))
        self.assertEqual(q.net_premium, Decimal('40000.00'))   # 1 crore * 0.25% * 1.6
        self.assertEqual(q.total_premium, Decimal('47200.00'))  # + 18% GST

    def test_age_without_band_uses_factor_one(self):
        q = quote('LIFE', Decimal('10000000'), date_of_birth=date(1990, 1, 1), on=date(2026, 1, 1))
        self.assertEqual(q.age_factor, Decimal('1'))

    def test_minimum_premium_applies(self):
        q = quote('LIFE', Decimal('100000'))
        self.assertEqual(q.net_premium, Decimal('3000.00'))

    def test_under_18_is_rejected(self):
        with self.assertRaises(RatingError):
            quote('LIFE', Decimal('100000'), date_of_birth=date(2015, 1, 1), on=date(2026, 1, 1))

    def test_no_claim_discount_is_capped(self):
        PremiumRule.objects.filter(pk=self.rule.pk).update(
            min_premium=0, ncd_percent_per_year=Decimal('10'), max_ncd_percent=Decimal('25'))
        q = quote('LIFE', Decimal('10000000'), no_claim_years=5)
        self.assertEqual(q.no_claim_discount_percent, Decimal('25'))
        self.assertEqual(q.net_premium, Decimal('18750.00'))  # 25000 less 25%


CORE_SCHEMA_SQL = """
create schema if not exists policy_test;
create table policy_test.customers (id bigserial primary key, kyc_status varchar(20) not null);
create table policy_test.policies (id bigserial primary key, product_code varchar(50) not null,
    status varchar(20) not null, premium numeric(15,2));
create table policy_test.claims (id bigserial primary key, policy_id bigint not null, status varchar(20) not null,
    loss_amount numeric(15,2) not null, created_at timestamp not null default now());
create table policy_test.claim_events (id bigserial primary key, claim_id bigint not null,
    event_type varchar(50) not null, event_ts timestamp not null default now());
insert into policy_test.customers (kyc_status) values ('VERIFIED'), ('VERIFIED'), ('PENDING');
insert into policy_test.policies (product_code, status, premium) values
    ('AUTO', 'ACTIVE', 20000), ('HOME', 'ACTIVE', 30000), ('AUTO', 'CANCELLED', 9999), ('LIFE', 'PENDING', null);
insert into policy_test.claims (policy_id, status, loss_amount) values (1, 'CLOSED', 5000), (2, 'FILED', 7000);
insert into policy_test.claim_events (claim_id, event_type, event_ts) values
    (1, 'FILED', now() - interval '10 hours'), (1, 'APPROVED', now()), (2, 'FILED', now());
"""


def _token():
    key = hashlib.sha256(settings.JWT_SECRET.encode()).digest()
    return jwt.encode({'sub': 'admin', 'role': 'ADMIN', 'exp': int(time.time()) + 600}, key, algorithm='HS256')


@override_settings(CORE_DB_SCHEMA='policy_test')
class AnalyticsTest(TestCase):
    def setUp(self):
        cache.clear()
        with connection.cursor() as cur:
            cur.execute(CORE_SCHEMA_SQL)
        self.auth = {'HTTP_AUTHORIZATION': f'Bearer {_token()}'}

    def test_login_required(self):
        self.assertEqual(self.client.get(reverse('analytics_summary')).status_code, 401)
        bad = {'HTTP_AUTHORIZATION': 'Bearer not-a-token'}
        self.assertEqual(self.client.get(reverse('analytics_summary'), **bad).status_code, 401)

    def test_summary(self):
        data = self.client.get(reverse('analytics_summary'), **self.auth).json()
        self.assertEqual(data['policies']['total'], 4)
        self.assertEqual(data['policies']['active'], 2)
        self.assertEqual(data['customers']['by_kyc_status'], {'VERIFIED': 2, 'PENDING': 1})
        self.assertEqual(data['gross_written_premium'], 50000.0)   # cancelled and pending excluded
        self.assertEqual(data['paid_losses'], 5000.0)              # only the approved claim
        self.assertEqual(data['loss_ratio'], 0.1)
        self.assertEqual(data['claims']['open'], 1)
        self.assertAlmostEqual(data['average_decision_hours'], 10.0, places=1)

    def test_premium_by_product(self):
        rows = {r['product_code']: r for r in
                self.client.get(reverse('analytics_by_product'), **self.auth).json()}
        self.assertEqual(rows['AUTO']['gross_written_premium'], 20000.0)
        self.assertEqual(rows['AUTO']['paid_losses'], 5000.0)
        self.assertEqual(rows['AUTO']['loss_ratio'], 0.25)
        self.assertEqual(rows['HOME']['claims'], 1)

    def test_claims_by_month_has_twelve_months(self):
        rows = self.client.get(reverse('analytics_claims_by_month'), **self.auth).json()
        self.assertEqual(len(rows), 12)
        self.assertEqual(rows[-1]['claims'], 2)
