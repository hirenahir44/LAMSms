import { Component, inject } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

@Component({
  selector: 'lams-workflow-placeholder',
  standalone: true,
  imports: [RouterLink],
  template: `
    <section class="page">
      <a class="back-link" routerLink="/">← Back to overview</a>
      <div class="eyebrow">MIGRATION WORKSPACE</div>
      <h1>{{ title }}</h1>
      <p class="intro">{{ description }}</p>
      <div class="notice">
        <span class="notice-icon">i</span>
        <div>
          <strong>This workflow is not connected yet</strong>
          <p>The new API currently provides a health check only. No legacy records or actions are exposed here.</p>
        </div>
      </div>
      <div class="next-step">
        <span class="step-number">01</span>
        <div>
          <strong>Next step</strong>
          <p>Verify the source workflow and database schema before defining its API contract.</p>
        </div>
      </div>
    </section>
  `,
  styles: [`
    .page { max-width: 900px; margin: 0 auto; padding: 38px 0 20px; }
    .back-link { color: #557865; font-size: 12px; text-decoration: none; }
    .back-link:hover { text-decoration: underline; }
    .eyebrow { margin-top: 43px; color: #71917d; font-size: 10px; font-weight: 700; letter-spacing: .14em; }
    h1 { margin: 10px 0 8px; color: #21382d; font-family: Georgia, serif; font-size: clamp(29px, 4vw, 38px); font-weight: 500; letter-spacing: -.025em; }
    .intro { max-width: 610px; margin: 0; color: #728078; font-size: 14px; line-height: 1.65; }
    .notice { display: flex; gap: 13px; margin-top: 32px; padding: 19px; border: 1px solid #e5e9e3; border-radius: 10px; background: #fff; }
    .notice-icon { display: grid; width: 23px; height: 23px; flex: 0 0 auto; place-items: center; border-radius: 50%; color: #547562; background: #edf4ee; font-family: Georgia, serif; font-size: 14px; }
    .notice strong, .next-step strong { color: #34463b; font-size: 13px; }
    .notice p, .next-step p { margin: 6px 0 0; color: #7a857e; font-size: 12px; line-height: 1.6; }
    .next-step { display: flex; gap: 13px; margin-top: 16px; padding: 18px 19px; border-radius: 10px; background: #edf3ee; }
    .step-number { color: #66836f; font-family: Georgia, serif; font-size: 18px; }
  `]
})
export class WorkflowPlaceholderComponent {
  private readonly route = inject(ActivatedRoute);
  readonly title = this.route.snapshot.data['title'] as string;
  readonly description = this.route.snapshot.data['description'] as string;
}
