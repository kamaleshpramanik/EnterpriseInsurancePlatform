from decimal import Decimal

from django.db import models


class PremiumRule(models.Model):
    """Rating rule for one product.

    premium = coverage x base_rate x age factor x term factor,
    less a no-claim discount, never below min_premium, plus tax.
    """
    product_code = models.CharField(max_length=50, unique=True)
    base_rate = models.DecimalField(max_digits=10, decimal_places=4,
                                    help_text='Annual rate per 1 unit of coverage, e.g. 0.0300 = 3%')
    tax_percent = models.DecimalField(max_digits=5, decimal_places=2, default=0,
                                      help_text='e.g. 18.00 for 18% GST')
    min_premium = models.DecimalField(max_digits=12, decimal_places=2, default=Decimal('0'),
                                      help_text='Floor for the premium before tax')
    ncd_percent_per_year = models.DecimalField(max_digits=5, decimal_places=2, default=Decimal('0'),
                                               help_text='No-claim discount earned per claim-free year')
    max_ncd_percent = models.DecimalField(max_digits=5, decimal_places=2, default=Decimal('0'),
                                          help_text='Cap on the total no-claim discount')

    def __str__(self):
        return f"{self.product_code} (base={self.base_rate}, tax={self.tax_percent}%)"


class AgeBand(models.Model):
    """Multiplier applied to a product's base premium for an age range (inclusive)."""
    rule = models.ForeignKey(PremiumRule, related_name='age_bands', on_delete=models.CASCADE)
    min_age = models.PositiveSmallIntegerField()
    max_age = models.PositiveSmallIntegerField()
    multiplier = models.DecimalField(max_digits=5, decimal_places=2)

    class Meta:
        ordering = ['rule', 'min_age']

    def __str__(self):
        return f"{self.rule.product_code} {self.min_age}-{self.max_age}: x{self.multiplier}"
