import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'lams-home',
  standalone: true,
  imports: [RouterLink],
  template: `
    <section class="page">
      <div class="welcome">
        <div>
          <div class="eyebrow">LAND &amp; ANNUITY MANAGEMENT SYSTEM</div>
          <h1>Welcome to your workspace</h1>
          <p>A modern foundation for LAMS workflows, designed for a careful, incremental migration.</p>
        </div>
        <div class="welcome-mark" aria-hidden="true"><span>土地</span><i></i></div>
      </div>

      <div class="section-heading">
        <div><h2>Workspaces</h2><p>Choose an area to explore the migration plan.</p></div>
        <span class="tag">5 AREAS</span>
      </div>

      <div class="workspace-grid">
        <a class="workspace-card" routerLink="/annuitants">
          <span class="card-icon">◉</span><span class="card-arrow">↗</span>
          <strong>Annuitants</strong>
          <span class="card-description">Profiles, nominees and related land records</span>
          <span class="card-status">NOT CONNECTED</span>
        </a>
        <a class="workspace-card" routerLink="/land">
          <span class="card-icon">⌖</span><span class="card-arrow">↗</span>
          <strong>Land management</strong>
          <span class="card-description">Land entries, awards, villages and phases</span>
          <span class="card-status">NOT CONNECTED</span>
        </a>
        <a class="workspace-card" routerLink="/approvals">
          <span class="card-icon">✓</span><span class="card-arrow">↗</span>
          <strong>Approvals</strong>
          <span class="card-description">Annuitant and land approval workflows</span>
          <span class="card-status">NOT CONNECTED</span>
        </a>
        <a class="workspace-card" routerLink="/annuity">
          <span class="card-icon">↗</span><span class="card-arrow">↗</span>
          <strong>Annuity &amp; payments</strong>
          <span class="card-description">Calculations, payment details and disbursements</span>
          <span class="card-status">NOT CONNECTED</span>
        </a>
        <a class="workspace-card" routerLink="/reports">
          <span class="card-icon">▤</span><span class="card-arrow">↗</span>
          <strong>Reports</strong>
          <span class="card-description">Land and annuity reporting workspace</span>
          <span class="card-status">NOT CONNECTED</span>
        </a>
      </div>

      <div class="foundation">
        <span class="foundation-icon">✳</span>
        <div><strong>Migration foundation</strong><p>API health is connected. Business data remains in the legacy application until each workflow is audited and migrated.</p></div>
        <span class="foundation-label">PHASE 01</span>
      </div>
    </section>
  `,
  styles: [`
    .page { max-width: 980px; margin: 0 auto; padding: 30px 0 12px; }
    .welcome { position: relative; display: flex; min-height: 202px; align-items: center; overflow: hidden; padding: 30px 36px; border-radius: 14px; color: #fff; background: linear-gradient(110deg, #224d3d, #31654d); }
    .eyebrow { color: #acd0b7; font-size: 10px; font-weight: 700; letter-spacing: .14em; }
    h1 { margin: 13px 0 9px; font-family: Georgia, serif; font-size: clamp(28px, 4vw, 38px); font-weight: 400; letter-spacing: -.025em; }
    .welcome p { max-width: 530px; margin: 0; color: #d1e2d6; font-size: 13px; line-height: 1.7; }
    .welcome-mark { position: absolute; right: 50px; display: grid; width: 134px; height: 134px; place-items: center; border: 1px solid #619074; border-radius: 50%; color: #8bb79a; opacity: .8; }
    .welcome-mark span { font-family: Georgia, serif; font-size: 40px; }
    .welcome-mark i { position: absolute; inset: 13px; border: 1px solid #619074; border-radius: 50%; }
    .section-heading { display: flex; align-items: center; justify-content: space-between; margin: 32px 0 16px; }
    h2 { margin: 0; color: #263b30; font-family: Georgia, serif; font-size: 21px; font-weight: 500; }
    .section-heading p { margin: 5px 0 0; color: #89928b; font-size: 12px; }
    .tag { padding: 6px 9px; border: 1px solid #e3e8e2; border-radius: 5px; color: #718076; font-size: 9px; font-weight: 700; letter-spacing: .08em; }
    .workspace-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 13px; }
    .workspace-card { position: relative; display: flex; min-height: 165px; flex-direction: column; align-items: flex-start; padding: 17px 18px 14px; border: 1px solid #e8ebe7; border-radius: 10px; color: inherit; background: #fff; text-decoration: none; transition: border-color 140ms ease, transform 140ms ease, box-shadow 140ms ease; }
    .workspace-card:hover { transform: translateY(-2px); border-color: #b9d1bf; box-shadow: 0 8px 24px #23392c0c; }
    .card-icon { display: grid; width: 30px; height: 30px; place-items: center; border-radius: 8px; color: #46745a; background: #edf4ee; font-size: 16px; }
    .card-arrow { position: absolute; top: 21px; right: 18px; color: #a1ada4; font-size: 14px; }
    .workspace-card strong { margin-top: 13px; color: #304337; font-size: 13px; font-weight: 650; }
    .card-description { margin-top: 5px; color: #87918a; font-size: 11px; line-height: 1.5; }
    .card-status { margin-top: auto; padding-top: 12px; color: #a17d50; font-size: 8px; font-weight: 700; letter-spacing: .1em; }
    .foundation { display: flex; align-items: center; gap: 14px; margin-top: 20px; padding: 17px 19px; border: 1px solid #dfe9df; border-radius: 10px; background: #f0f5ef; }
    .foundation-icon { color: #567d60; font-size: 19px; }
    .foundation strong { color: #344c39; font-size: 12px; }
    .foundation p { margin: 4px 0 0; color: #78877b; font-size: 11px; line-height: 1.5; }
    .foundation-label { margin-left: auto; color: #718875; font-size: 9px; font-weight: 700; letter-spacing: .1em; white-space: nowrap; }
    @media (max-width: 900px) { .workspace-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
    @media (max-width: 560px) { .welcome { min-height: 190px; padding: 24px; } .welcome-mark { right: -40px; opacity: .28; } .workspace-grid { grid-template-columns: 1fr; } .workspace-card { min-height: 145px; } .foundation { align-items: flex-start; } .foundation-label { display: none; } }
  `]
})
export class HomeComponent {}
