from django.db import migrations


def add_auto_rule(apps, schema_editor):
    PremiumRule = apps.get_model('pricing', 'PremiumRule')
    PremiumRule.objects.get_or_create(
        product_code='AUTO', defaults={'base_rate': 0.05, 'tax_percent': 5.0}
    )


class Migration(migrations.Migration):
    dependencies = [('pricing', '0001_initial')]
    operations = [migrations.RunPython(add_auto_rule, reverse_code=migrations.RunPython.noop)]
