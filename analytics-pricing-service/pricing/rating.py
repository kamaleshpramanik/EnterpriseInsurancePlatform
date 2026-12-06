"""Premium rating engine, kept separate from HTTP so it is easy to test."""
from dataclasses import dataclass
from datetime import date
from decimal import ROUND_HALF_UP, Decimal

from .models import PremiumRule

CENT = Decimal('0.01')


class RatingError(ValueError):
    pass


@dataclass
class Quote:
    product_code: str
    coverage_amount: Decimal
    base_premium: Decimal
    age: int | None
    age_factor: Decimal
    term_days: int
    term_factor: Decimal
    no_claim_discount_percent: Decimal
    no_claim_discount: Decimal
    net_premium: Decimal
    tax_percent: Decimal
    tax: Decimal
    total_premium: Decimal

    def as_dict(self):
        return {k: (float(v) if isinstance(v, Decimal) else v) for k, v in self.__dict__.items()}


def age_on(dob: date, on: date) -> int:
    return on.year - dob.year - ((on.month, on.day) < (dob.month, dob.day))


def quote(product_code: str, coverage_amount: Decimal, *, date_of_birth: date | None = None,
          on: date | None = None, term_days: int = 365, no_claim_years: int = 0) -> Quote:
    if coverage_amount <= 0:
        raise RatingError('coverage_amount must be positive')
    if term_days < 1 or term_days > 3660:
        raise RatingError('term_days must be between 1 and 3660')
    if no_claim_years < 0:
        raise RatingError('no_claim_years cannot be negative')
    try:
        rule = PremiumRule.objects.get(product_code=product_code)
    except PremiumRule.DoesNotExist:
        raise RatingError(f'Unknown product_code {product_code}')

    age = None
    age_factor = Decimal('1')
    if date_of_birth is not None:
        age = age_on(date_of_birth, on or date.today())
        if age < 18:
            raise RatingError('Customer must be at least 18')
        band = rule.age_bands.filter(min_age__lte=age, max_age__gte=age).first()
        if band:
            age_factor = band.multiplier

    term_factor = (Decimal(term_days) / Decimal(365)).quantize(Decimal('0.0001'))
    base = coverage_amount * rule.base_rate * age_factor * term_factor

    ncd_percent = min(rule.ncd_percent_per_year * no_claim_years, rule.max_ncd_percent)
    discount = base * ncd_percent / 100
    net = max(base - discount, rule.min_premium)
    tax = net * rule.tax_percent / 100

    r = lambda d: d.quantize(CENT, rounding=ROUND_HALF_UP)  # noqa: E731
    net_r, tax_r = r(net), r(tax)
    return Quote(product_code, coverage_amount, r(base), age, age_factor, term_days, term_factor,
                 ncd_percent, r(discount), net_r, rule.tax_percent, tax_r, net_r + tax_r)
