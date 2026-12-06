from django.apps import AppConfig


class PricingConfig(AppConfig):
    name = 'pricing'
    # The app's tables were created with 32-bit ids; keep them.
    default_auto_field = 'django.db.models.AutoField'
