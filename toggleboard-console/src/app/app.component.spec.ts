import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AppComponent } from './app.component';
import { routes } from './app.routes';
import { environment } from '../environments/environment';

describe('AppComponent', () => {
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AppComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter(routes)],
    }).compileComponents();

    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should create the shell and load environments on init', () => {
    const fixture = TestBed.createComponent(AppComponent);
    fixture.detectChanges();

    const req = httpMock.expectOne(`${environment.apiBaseUrl}/api/v1/environments`);
    req.flush([{ key: 'prod', name: 'Production', apiKey: 'abc', createdAt: new Date().toISOString() }]);

    expect(fixture.componentInstance).toBeTruthy();
    expect(fixture.componentInstance.context.environments().length).toBe(1);
  });

  it('shows a prompt to create an environment when none exist', () => {
    const fixture = TestBed.createComponent(AppComponent);
    fixture.detectChanges();

    const req = httpMock.expectOne(`${environment.apiBaseUrl}/api/v1/environments`);
    req.flush([]);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('.no-env')?.textContent).toContain('No environments');
  });

  it('grows the header to fit wrapped context controls instead of covering the page content', () => {
    const fixture = TestBed.createComponent(AppComponent);
    const wrapper = document.createElement('div');
    wrapper.style.width = '637px';
    wrapper.appendChild(fixture.nativeElement);
    document.body.appendChild(wrapper);

    try {
      fixture.detectChanges();
      const req = httpMock.expectOne(`${environment.apiBaseUrl}/api/v1/environments`);
      req.flush([{ key: 'prod', name: 'Production', apiKey: 'abc', createdAt: new Date().toISOString() }]);
      fixture.detectChanges();

      const compiled = fixture.nativeElement as HTMLElement;
      const controls = compiled.querySelector('.context-controls')!.getBoundingClientRect();
      const content = compiled.querySelector('.content')!.getBoundingClientRect();

      expect(controls.bottom).toBeLessThanOrEqual(content.top + 0.5);
    } finally {
      wrapper.remove();
    }
  });
});
