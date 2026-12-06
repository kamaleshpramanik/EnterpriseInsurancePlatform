from django.urls import path

from . import views

urlpatterns = [
    path('premium/calculate/', views.calculate_premium, name='calculate_premium'),
    path('premium/products/', views.products, name='products'),
    path('analytics/summary/', views.analytics_summary, name='analytics_summary'),
    path('analytics/premium-by-product/', views.analytics_by_product, name='analytics_by_product'),
    path('analytics/claims-by-month/', views.analytics_claims_by_month, name='analytics_claims_by_month'),
    path('health/', views.health_check, name='health'),
]
