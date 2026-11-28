from django.urls import path, include
from django.contrib import admin

urlpatterns = [
    path('admin/', admin.site.urls),
    path('api/v1/', include('pricing.urls')),
    path('health/', lambda request: HttpResponse('{"status":"UP"}', content_type='application/json')),
]
