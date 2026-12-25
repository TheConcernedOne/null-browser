CSS = r"""
/* ---------- v1.2.0 additions (base tokens come from base.css) ---------- */
figure{--er:#FFB4AB}figure.light{--er:#B3261E}figure.private{--er:#FFB4AB;--sheet1:#42305A;--sheet2:#31214A;--w:rgba(10,0,24,.34)}
.phone [hidden]{display:none!important}
main>h2{font-size:22px;line-height:28px;margin:64px 0 4px}main>h2 .n{color:#675e63;font-weight:500}
.intro{max-width:72ch;margin:0 0 16px}.sheetrow{margin-top:20px}
.calls{max-width:80ch;margin:0 0 24px;padding-left:0;list-style:none}.calls li{margin:0 0 8px}
.phone .v-btn{display:flex;align-items:center;justify-content:center;gap:8px;min-height:56px;width:100%;padding:0 20px;font-weight:600;font-size:16px;text-align:center;border-radius:16px}
.phone .v-btn.sm{min-height:48px;width:auto;padding:0 14px;font-size:14px}.v-btn .i{width:20px;height:20px}
.phone .v-btn.txt{background:none;box-shadow:none;color:var(--mut)}
.btnrow{display:grid;gap:8px;padding-top:12px}.btnrow.two{grid-template-columns:1fr 1fr}
.fld{min-height:56px;display:flex;align-items:center;gap:8px;padding:0 4px 0 16px;border-radius:14px;font-size:16px}.fld .fv{flex:1;min-width:0;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.fld .dots{letter-spacing:.18em;font-size:20px}.fld .ph{color:var(--mut)}
.fld.bad{box-shadow:var(--wi),inset 0 0 0 2px var(--er)}.errt{display:block;padding:8px 16px 0;font-size:14px;line-height:20px;color:var(--er);font-weight:600}
.fld .ib{width:48px;height:48px}.fld .caret{display:inline-block;width:2px;height:22px;background:var(--ac);vertical-align:-5px;margin-left:1px}
.st{font-family:var(--t),sans-serif;font-weight:var(--tw);letter-spacing:var(--tt);font-size:20px;line-height:28px;margin:0;padding:4px 4px 12px}
.sheet .st{padding-top:0}
.sheet h5.nocap{padding:12px 4px 8px}
.pop{position:absolute;z-index:6;min-width:216px;padding:8px;border-radius:20px;background:linear-gradient(var(--sheet1),var(--sheet2));box-shadow:inset 0 1px 1px -.5px var(--hi),var(--shL)}
.pop div{height:48px;display:flex;align-items:center;gap:12px;padding:0 12px;border-radius:12px;font-size:16px}.pop div .i{width:22px;height:22px;color:var(--mut)}
.pop div.dng{color:var(--er)}.pop div.dng .i{color:var(--er)}
/* tray */
.tbar{flex:none;height:64px;display:flex;align-items:center;padding:0 4px}.tbar h4{flex:1;padding-left:4px}.tbar .ib{display:grid}
.tray2{flex:1;min-height:0;overflow:hidden;padding:4px 14px 0}.tray2 h5{padding-top:12px}
.tray2 .g2{row-gap:12px}
.tc.grp2{height:178px}.pv.gp{background:none;box-shadow:none;display:grid;grid-template-columns:1fr 1fr;gap:6px;border-radius:0}.pv.gp u{border-radius:8px;background:hsl(var(--h) 36% 60%);box-shadow:0 1px 3px rgba(0,0,0,.25)}.light .pv.gp u{background:hsl(var(--h) 40% 66%)}.pv.gp u:nth-child(2){background:hsl(calc(var(--h) + 40) 34% 60%)}.pv.gp u:nth-child(3){background:#fff}.pv.gp u:nth-child(4){background:hsl(calc(var(--h) - 40) 34% 64%)}
.pv.lk{background:var(--w);box-shadow:var(--wi);display:grid;place-items:center;color:var(--mut);border-radius:12px}.pv.lk .i{width:36px;height:36px;stroke-width:1.5}
.th .mk{width:18px;height:18px;flex:none;color:var(--mut)}
.th button.bt{width:48px;height:48px;margin:-2px -8px -2px 0;display:grid;place-items:center}.th button.bt .i{width:18px;height:18px}
.th{height:44px}.tc{height:178px}
.bb2{position:absolute;inset:auto 12px 16px;height:72px;border-radius:24px;padding:0 8px 0 4px;display:flex;align-items:center;gap:4px}.bb2 .seg{flex:1;min-width:0;justify-content:center}.bb2 .seg button{padding:0 14px!important;flex:1;justify-content:center;white-space:nowrap}
.bb2 .ib{width:48px;height:48px}.phone button.fab{width:56px;height:56px;border-radius:18px;display:grid;place-items:center;flex:none}
.tools{display:flex;align-items:center;justify-content:space-between;padding:12px 0 0}.tools h5{padding:0}.tools button.txt{min-height:48px;padding:0 8px!important;margin-right:-8px}
.sel .ck{width:24px;height:24px;border-radius:8px;display:grid;place-items:center;background:linear-gradient(var(--a1),var(--a2));color:var(--ai)}.sel .ck .i{width:16px;height:16px;stroke-width:3}
.tc.dim{opacity:.55}
/* group sheet rows */
.rows{padding:0 4px}.rowt{display:flex;align-items:center;gap:12px;min-height:56px}.rowt span{flex:1;min-width:0;font-size:16px;line-height:22px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}.rowt small{white-space:nowrap}
.gh{display:flex;align-items:center;gap:8px;padding:4px 0 8px}.gh h4{flex:1;font-size:20px;line-height:28px}.gh .mk{width:24px;height:24px;color:var(--mut)}
.disc.lg{width:40px;height:40px;font-size:16px}
/* settings bits */
.nr em{margin-right:-4px}.sr.nr>.i{width:20px;height:20px;color:var(--mut)}.nr{cursor:pointer}
.v-seg{padding:4px 12px}.phone .v-seg button{flex:1;min-height:48px;padding:0 12px!important;text-align:center;justify-content:center}
.slider{position:relative;height:48px;display:flex;align-items:center}.slider .tr{position:absolute;left:0;right:0;height:10px;border-radius:5px;background:var(--w);box-shadow:var(--wi)}.slider .fl{position:absolute;left:0;height:10px;border-radius:5px;background:linear-gradient(var(--a1),var(--a2))}.slider .th2{position:absolute;width:28px;height:28px;margin-left:-14px;border-radius:50%;background:linear-gradient(#fff,#D9D2D6);box-shadow:0 2px 5px rgba(0,0,0,.45),inset 0 1px 0 #fff}
.kv{display:flex;align-items:center;gap:12px;min-height:48px}.kv span{flex:1}.kv em{font-style:normal;font-size:14px;color:var(--mut)}
/* wheel */
.wheelbox{display:grid;place-items:center;padding:8px 0}.wheel{position:relative;width:172px;height:172px;border-radius:50%;background:radial-gradient(circle,var(--wc) 0,color-mix(in srgb,var(--wc) 0%,transparent) 62%),conic-gradient(hsl(0 62% var(--wl)),hsl(60 62% var(--wl)),hsl(120 62% var(--wl)),hsl(180 62% var(--wl)),hsl(240 62% var(--wl)),hsl(300 62% var(--wl)),hsl(360 62% var(--wl)));box-shadow:var(--wi),0 0 0 8px var(--w),var(--sh);--wc:#8a8588;--wl:52%}
.light .wheel{--wl:58%;--wc:#cfc7c2}.wheel .zone{position:absolute;inset:0;border-radius:50%;background:radial-gradient(circle,transparent 0,transparent 80%,rgba(0,0,0,.28) 80.4%);pointer-events:none}.light .wheel .zone{background:radial-gradient(circle,transparent 0,transparent 80%,rgba(255,255,255,.55) 80.4%)}
.dot{position:absolute;width:48px;height:48px;margin:-24px 0 0 -24px;display:grid;place-items:center}.dot i{width:28px;height:28px;border-radius:50%;background:var(--dc);box-shadow:0 0 0 3px #fff,0 3px 8px rgba(0,0,0,.5)}.dot.on i{box-shadow:0 0 0 3px #fff,0 0 0 5px var(--ink),0 3px 8px rgba(0,0,0,.5)}
.chipsr{display:flex;align-items:center;gap:4px}.cdot{width:48px;height:48px;display:grid!important;place-items:center}.cdot i{width:32px;height:32px;border-radius:50%;background:var(--dc);box-shadow:0 2px 6px rgba(0,0,0,.4)}.cdot.on i{box-shadow:0 0 0 2px var(--ink),0 0 0 4px var(--w)}
.qp{display:flex;justify-content:space-between;padding:2px 0}.qp button{width:48px;height:48px;display:grid;place-items:center}.qp i{width:40px;height:40px;border-radius:50%;background:radial-gradient(circle at 38% 26%,color-mix(in srgb,var(--c) 62%,#fff),var(--c) 48%,color-mix(in srgb,var(--c) 80%,#000));box-shadow:0 3px 7px -1px rgba(0,0,0,.45)}.qp .on i{outline:2px solid var(--ink);outline-offset:3px}
.tint{--g:var(--gd);--ac:var(--ad);--ai:var(--id);--a1:color-mix(in srgb,var(--ad) 78%,#fff);--a2:color-mix(in srgb,var(--ad) 90%,#000)}
.tint.light{--g:var(--gl);--ac:var(--al);--ai:var(--il);--a1:color-mix(in srgb,var(--al) 82%,#fff);--a2:color-mix(in srgb,var(--al) 88%,#000)}
/* address and site chip */
.addr .chip{height:48px;display:flex;align-items:center;margin:0 4px 0 -10px;flex:none}.chip span{height:32px;display:flex;align-items:center;gap:6px;padding:0 6px 0 10px;border-radius:16px;background:linear-gradient(var(--t1),var(--t2));box-shadow:inset 0 1px 1px -.5px var(--hi),var(--sh);font-size:14px;font-weight:600;white-space:nowrap}.chip .i{width:16px;height:16px}.chip .lo{width:16px;height:16px}
.addr .typed{flex:1;min-width:0;white-space:nowrap;overflow:hidden}
.sug{padding:4px 6px 0;overflow:hidden}.sug .rt{padding:0 8px;min-height:56px;border-radius:14px}.sug .rt.hl{background:var(--w);box-shadow:var(--wi)}.sug .rt span b{font-weight:600}.sug .rt .i{color:var(--mut)}
.lo2{width:24px;height:24px;flex:none}
/* downloads */
.dli{display:flex;align-items:center;gap:12px;padding:12px 0}.dli .fi{width:40px;height:40px;border-radius:12px;display:grid;place-items:center;flex:none;color:var(--mut)}.dli .tx{flex:1;min-width:0}.dli .tx b{display:block;font-weight:600;font-size:16px;line-height:22px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}.dli small{display:block;margin-top:2px}.dli .tx small.er{color:var(--er);font-weight:600}
.prog{height:8px;border-radius:4px;margin:8px 0 6px;background:var(--w);box-shadow:var(--wi);overflow:hidden}.prog i{display:block;height:100%;border-radius:4px;background:linear-gradient(var(--a1),var(--a2))}.prog.paused i{background:var(--mut);opacity:.7}
.ibq{width:48px;height:48px;border-radius:14px;display:grid!important;place-items:center;flex:none}.dli .ibq .i{width:22px;height:22px}
.dact{display:flex;gap:8px}
.dli.run .tx small,.dli.pau .tx small{color:var(--mut)}
/* notification shade */
.shade .phone{background:linear-gradient(#1D1B1F,#141216);color:#EDE7EC}.light.shade .phone{background:linear-gradient(#E9E3E0,#DDD6D2);color:#231E22}
.ntf{margin:0 12px 8px;padding:12px 16px 4px;border-radius:24px;background:#2B2830;box-shadow:0 1px 2px rgba(0,0,0,.3),0 8px 20px -8px rgba(0,0,0,.5)}.light .ntf{background:#FBF8F5;box-shadow:0 1px 2px rgba(78,52,38,.1),0 8px 20px -8px rgba(78,52,38,.25)}
.ntf .hd2{display:flex;align-items:center;gap:8px;font-size:12px;line-height:16px;color:#B8AFB6}.light .ntf .hd2{color:#5A5156}.ntf .hd2 .app{width:18px;height:18px;border-radius:5px;background:#111;display:grid;place-items:center}.ntf .hd2 .app svg{width:14px;height:14px}
.ntf b{display:block;margin-top:6px;font-size:14px;line-height:20px;font-weight:600}.ntf .sub{font-size:14px;line-height:20px;color:#B8AFB6}.light .ntf .sub{color:#5A5156}
.ntf .np{height:6px;border-radius:3px;margin:8px 0 4px;background:rgba(255,255,255,.14);overflow:hidden}.light .ntf .np{background:rgba(0,0,0,.1)}.ntf .np i{display:block;height:100%;background:#F4B48A}.light .ntf .np i{background:#9A4F28}
.ntf .na{display:flex;gap:4px;margin:0 -8px}.ntf .na button{min-height:48px;padding:0 12px!important;font-size:14px;font-weight:600;color:#F4B48A;border-radius:12px}.light .ntf .na button{color:#9A4F28}
/* generator + web form */
.form{padding:12px 16px}.form label{display:block;margin:14px 0 6px;font-size:13px;color:#4a464b}.form .inp{height:48px;border-radius:10px;background:#F1EFF2;display:flex;align-items:center;padding:0 12px;font-size:16px;color:#1F1D20}
.pw{font:500 20px/28px "Roboto Mono",ui-monospace,Consolas,monospace;letter-spacing:.02em;word-break:break-all;padding:14px 4px 14px 16px}
.pw .d{color:var(--ink);font-weight:700}.pw .s2{color:var(--ink);font-weight:700}
.fld.pwf{align-items:center;padding:0 4px 0 0}.fld.pwf .fv{white-space:normal;overflow:visible;text-overflow:clip}.pw .d{font-weight:700}
/* snack + dialog */
.snack{position:absolute;inset:auto 14px 24px;min-height:64px;border-radius:20px;padding:0 4px 0 16px;display:flex;align-items:center;gap:12px;font-size:16px;z-index:5}.snack span{flex:1}.snack button.txt{min-height:48px;padding:0 12px!important;font-weight:600;font-size:14px;color:var(--ac)}
.spin{width:22px;height:22px;flex:none;border-radius:50%;box-shadow:inset 0 0 0 3px var(--w);border-top:3px solid var(--ac);animation:vr 1s linear infinite}@keyframes vr{to{rotate:360deg}}
.dlg{position:absolute;inset:auto 20px;top:50%;translate:0 -50%;padding:24px 20px 12px;border-radius:28px;background:linear-gradient(var(--sheet1),var(--sheet2) 45%);box-shadow:inset 0 1px 1px -.5px var(--hi),var(--shL);z-index:5}.dlg .st{padding:0 4px 12px;font-size:22px}.dlg p{margin:0 4px 16px;font-size:16px;line-height:24px;color:var(--mut)}.dlg .btnrow{padding-top:8px}
.warn{display:flex;gap:12px;align-items:flex-start;margin:0 4px 16px;font-size:16px;line-height:24px}.warn .i{color:var(--er);margin-top:0}
/* new tab */
.ntp2{position:absolute;inset:0;padding:32px 14px 16px;display:flex;flex-direction:column}
.ntp2 .blank{flex:1}
.bmrow{display:flex;align-items:center;gap:12px;min-height:56px;padding:0 4px}.bmrow span{flex:1;min-width:0}.bmrow b{display:block;font-weight:500;font-size:16px;line-height:22px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
/* widget */
.home .phone{background:linear-gradient(165deg,#34495A,#56686D 55%,#8A7F74);color:#fff}.home.lt .phone{background:linear-gradient(165deg,#D6E1E8,#E6E3DA 55%,#EFE0D2);color:#231E22}
.wg{position:relative;display:flex;align-items:center;gap:8px;padding:8px;border-radius:28px;font-family:Roboto,"Segoe UI",system-ui,sans-serif;background:linear-gradient(#2E2A33,#25222A);box-shadow:inset 0 1px 0 rgba(255,255,255,.14),0 6px 14px -4px rgba(0,0,0,.5);color:#EDE7EC}
.wg.lt{background:linear-gradient(#FFFFFF,#F4EFEB);box-shadow:inset 0 1px 0 #fff,0 6px 14px -4px rgba(78,52,38,.35);color:#231E22}
.wg .sb{flex:1;min-width:0;height:48px;border-radius:24px;display:flex;align-items:center;gap:10px;padding:0 16px;background:rgba(0,0,0,.28);box-shadow:inset 0 2px 4px rgba(0,0,0,.35);font-size:14px;color:#C9C1C8}.wg.lt .sb{background:rgba(78,52,38,.09);box-shadow:inset 0 2px 4px rgba(78,52,38,.15);color:#5A5156}.wg .sb .i{width:20px;height:20px;flex:none}.wg .sb span{overflow:hidden;white-space:nowrap;text-overflow:ellipsis}
.wg .wb{width:48px;height:48px;flex:none;border-radius:50%;display:grid;place-items:center;background:linear-gradient(#4A434C,#352F38);box-shadow:inset 0 1px 0 rgba(255,255,255,.15),0 2px 5px rgba(0,0,0,.35);color:#EDE7EC}.wg.lt .wb{background:linear-gradient(#FFFFFF,#EDE4DE);box-shadow:inset 0 1px 0 #fff,0 2px 5px rgba(78,52,38,.25);color:#231E22}.wg .wb.pv2{background:linear-gradient(#5B4570,#3E2C52);color:#F5EDFF}.wg.lt .wb.pv2{background:linear-gradient(#EBD9FA,#DCC3F2);color:#3D1B58}.wg .wb .i{width:24px;height:24px}
.wlabel{position:absolute;font-size:11px;text-align:center;width:80px;color:inherit}
.apps{display:grid;grid-template-columns:repeat(4,1fr);gap:22px 8px;padding:20px 16px;font-size:11px;text-align:center}.apps div{display:grid;gap:6px;justify-items:center}.apps i{width:52px;height:52px;border-radius:16px;background:hsl(var(--h) 45% 55%);box-shadow:0 4px 10px -2px rgba(0,0,0,.35)}
.sizes{display:flex;flex-direction:column;gap:20px;padding:24px 16px}.sizes small{color:inherit;opacity:.85;font-size:12px;margin-bottom:6px}
.tint{--cap:#B3ABB2;--mut:#C9C1C8}.tint.light{--cap:#4F464B;--mut:#4A4146}
.crow{display:flex;gap:6px;align-items:stretch;margin:0 0 8px;flex-wrap:wrap}.cl{width:92px;font-size:14px;line-height:20px;display:flex;align-items:center;font-weight:600}
.cs{width:72px;height:96px;border-radius:14px;padding:8px;display:flex;flex-direction:column;justify-content:space-between;font-size:12px;box-shadow:0 1px 2px rgba(0,0,0,.2)}.cs b{font:600 20px/24px "Rethink Sans",sans-serif}.cs i{font-style:normal;font-weight:600;border-radius:8px;padding:2px 6px;text-align:center}
.mh{font-size:16px;margin:24px 0 8px}
figure.light .qp{--q0:#9A4F28!important;--q1:#356239!important;--q2:#275C88!important;--q3:#6143A8!important;--q4:#983857!important}
/* readme */
.rd{width:404px;max-width:100%;padding:4px 10px 18px;font:400 14px/20px "Hanken Grotesk",sans-serif;color:var(--rm);background:var(--rbg);border-radius:20px;--rm:#B3AAB1;--rt:#EDE6EA;--ra:#F6B58C;--rline:rgba(246,181,140,.35);--rraised:linear-gradient(#373239,#29252C);--rlight:rgba(255,255,255,.13);--rshade:0 6px 16px -4px rgba(0,0,0,.5);--rtile:linear-gradient(#4A434C,#352F38);--rbg:#0d1117}
.rdl .rd,.light .rd{--rm:#5F565B;--rt:#231E22;--ra:#9A4F28;--rline:rgba(154,79,40,.35);--rraised:linear-gradient(#FFFFFF,#F5F0EC);--rlight:rgba(255,255,255,.95);--rshade:0 6px 16px -4px rgba(78,52,38,.28);--rtile:linear-gradient(#FFFFFF,#EDE4DE);--rbg:#fff}
.rd b{display:block;font:600 16px/22px "Rethink Sans",sans-serif;letter-spacing:-.01em;color:var(--rt)}.rd .features{border-radius:24px;padding:12px 16px;background:var(--rraised);box-shadow:var(--rshade),inset 0 1px 0 var(--rlight)}
.rd .row{display:flex;align-items:center;gap:16px;height:64px}.rd .row>i{flex:none;width:44px;height:44px;border-radius:14px;display:grid;place-items:center;background:var(--rtile);box-shadow:0 3px 8px -2px rgba(0,0,0,.28),inset 0 1px 0 var(--rlight)}.rd .row svg{width:22px;height:22px;fill:var(--ra)}.rd .row svg.st2{fill:none;stroke:var(--ra);stroke-width:1.8;stroke-linecap:round;stroke-linejoin:round}.rd p{margin:0}
.rd .soon{padding:4px 16px}.rd .step{position:relative;display:flex;gap:20px;height:64px;padding-left:4px}.rd .step u{flex:none;width:14px;height:14px;margin-top:4px;border-radius:50%;border:2px solid var(--ra);text-decoration:none}.rd .step:after{content:"";position:absolute;left:10px;top:24px;height:38px;border-left:2px dotted var(--rline)}.rd .step:last-child:after{display:none}
.rdwrap{display:flex;flex-wrap:wrap;gap:16px;align-items:flex-start;padding:8px 0}
.rdwrap .rd{border-radius:16px}
@media(max-width:420px){.sheetrow{grid-template-columns:1fr;justify-items:center}}
"""
CSS += """
.th button{width:48px;height:48px;margin:-2px -10px -2px -8px}.tools button.txt{min-width:48px}.chip button{min-height:48px;display:flex!important;align-items:center}
"""
