from decimal import Decimal

from django.db import migrations, models
import django.db.models.deletion

# Illustrative Indian-market style rates: annual rate on coverage, 18% GST.
RULES = {
    'AUTO': dict(base_rate=Decimal('0.0300'), tax_percent=Decimal('18'), min_premium=Decimal('2500'),
                 ncd_percent_per_year=Decimal('10'), max_ncd_percent=Decimal('50')),
    'HOME': dict(base_rate=Decimal('0.0040'), tax_percent=Decimal('18'), min_premium=Decimal('1500'),
                 ncd_percent_per_year=Decimal('5'), max_ncd_percent=Decimal('20')),
    'LIFE': dict(base_rate=Decimal('0.0025'), tax_percent=Decimal('18'), min_premium=Decimal('3000'),
                 ncd_percent_per_year=Decimal('0'), max_ncd_percent=Decimal('0')),
}
AGE_BANDS = {
    'AUTO': [(18, 24, '1.50'), (25, 60, '1.00'), (61, 100, '1.20')],
    'LIFE': [(18, 30, '0.80'), (31, 45, '1.00'), (46, 60, '1.60'), (61, 100, '2.50')],
}


def seed(apps, schema_editor):
    PremiumRule = apps.get_model('pricing', 'PremiumRule')
    AgeBand = apps.get_model('pricing', 'AgeBand')
    for code, values in RULES.items():
        rule, _ = PremiumRule.objects.update_or_create(product_code=code, defaults=values)
        for lo, hi, mult in AGE_BANDS.get(code, []):
            AgeBand.objects.get_or_create(rule=rule, min_age=lo, max_age=hi,
                                          defaults={'multiplier': Decimal(mult)})


class Migration(migrations.Migration):
    dependencies = [('pricing', '0002_seed_auto_rule')]
    operations = [
        migrations.AlterField('premiumrule', 'base_rate',
                              models.DecimalField(max_digits=10, decimal_places=4,
                                                  help_text='Annual rate per 1 unit of coverage, e.g. 0.0300 = 3%')),
        migrations.AlterField('premiumrule', 'tax_percent',
                              models.DecimalField(max_digits=5, decimal_places=2, default=0,
                                                  help_text='e.g. 18.00 for 18% GST')),
        migrations.AddField('premiumrule', 'min_premium',
                            models.DecimalField(max_digits=12, decimal_places=2, default=Decimal('0'),
                                                help_text='Floor for the premium before tax')),
        migrations.AddField('premiumrule', 'ncd_percent_per_year',
                            models.DecimalField(max_digits=5, decimal_places=2, default=Decimal('0'),
                                                help_text='No-claim discount earned per claim-free year')),
        migrations.AddField('premiumrule', 'max_ncd_percent',
                            models.DecimalField(max_digits=5, decimal_places=2, default=Decimal('0'),
                                                help_text='Cap on the total no-claim discount')),
        migrations.CreateModel(
            name='AgeBand',
            fields=[
                ('id', models.AutoField(auto_created=True, primary_key=True, serialize=False, verbose_name='ID')),
                ('min_age', models.PositiveSmallIntegerField()),
                ('max_age', models.PositiveSmallIntegerField()),
                ('multiplier', models.DecimalField(max_digits=5, decimal_places=2)),
                ('rule', models.ForeignKey(on_delete=django.db.models.deletion.CASCADE,
                                           related_name='age_bands', to='pricing.premiumrule')),
            ],
            options={'ordering': ['rule', 'min_age']},
        ),
        migrations.RunPython(seed, reverse_code=migrations.RunPython.noop),
    ]
