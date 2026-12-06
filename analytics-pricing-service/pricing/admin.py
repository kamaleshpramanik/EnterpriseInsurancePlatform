from django.contrib import admin

from .models import AgeBand, PremiumRule


class AgeBandInline(admin.TabularInline):
    model = AgeBand
    extra = 0


@admin.register(PremiumRule)
class PremiumRuleAdmin(admin.ModelAdmin):
    list_display = ('product_code', 'base_rate', 'tax_percent', 'min_premium', 'ncd_percent_per_year',
                    'max_ncd_percent')
    inlines = [AgeBandInline]
