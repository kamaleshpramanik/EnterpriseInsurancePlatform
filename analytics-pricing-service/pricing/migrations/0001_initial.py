from django.db import migrations, models

def create_initial_rules(apps, schema_editor):
    PremiumRule = apps.get_model('pricing', 'PremiumRule')
    PremiumRule.objects.bulk_create([
        PremiumRule(product_code='HOME', base_rate=0.04, tax_percent=5.0),
        PremiumRule(product_code='LIFE', base_rate=0.03, tax_percent=5.0),
    ])

class Migration(migrations.Migration):
    initial = True
    dependencies = []
    operations = [
        migrations.CreateModel(
            name='PremiumRule',
            fields=[
                ('id', models.AutoField(auto_created=True, primary_key=True, serialize=False, verbose_name='ID')),
                ('product_code', models.CharField(max_length=50, unique=True)),
                ('base_rate', models.DecimalField(decimal_places=2, max_digits=10)),
                ('tax_percent', models.DecimalField(decimal_places=2, max_digits=5, default=0)),
            ],
        ),
        migrations.RunPython(create_initial_rules, reverse_code=migrations.RunPython.noop),
    ]
