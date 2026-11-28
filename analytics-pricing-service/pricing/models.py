from django.db import models

class PremiumRule(models.Model):
    """Simple rule that defines a base rate and tax for a product code.
    In a real system this would be far richer (rating tables, tiers, etc.)."""
    product_code = models.CharField(max_length=50, unique=True)
    base_rate = models.DecimalField(max_digits=10, decimal_places=2)  # e.g. $0.05 per $1 of coverage
    tax_percent = models.DecimalField(max_digits=5, decimal_places=2, default=0)  # e.g. 5.00 for 5%

    def __str__(self):
        return f"{self.product_code} (base={self.base_rate}, tax={self.tax_percent}%)"
