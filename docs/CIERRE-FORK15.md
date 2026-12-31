# Cierre documental fork.15 — estado real y prueba amplia

Autor: Situs. Base: main ec0490b (merge PR #8, bump 1161 / 1.15.11).
Estado: mergeado, **sin verificar en dispositivo**. Tag y Release fork.15 no cortados: solo por orden del presidente.

## Qué entró (PRs mergeadas)

- #4 auto-ocultar dock tras inactividad.
- #5 F11 escritorios virtuales: runtime, conmutación y sonda privilegiada.
- #6 Alt+Tab visual (apagado por defecto).
- #7 F10 trackpad en pantalla con inyección Shizuku sondeada; el código de transacción de injectInputEvent se lee del Stub del framework en runtime (84bacee), con degradación honesta si la reflexión falla.
- #8 bump fork.15.

Las cuatro features van apagadas por defecto. CI y tests prueban la lógica pura; lo privilegiado (ocultar ventana freeform de verdad, inyección con identidad shell en el dispositivo, ganar Alt+Tab al sistema) **no está probado**.

Matices de alcance: F10 v1 actúa sobre la pantalla principal, no promete el monitor; F11 excluye displays externos. No llamarlos en notas de release sin ese matiz.

## Documentos desactualizados que esto reconcilia

ROADMAP aún decía F10 triado y F11 sin integración; CHANGELOG-FORK y FORK quedaron en fork.14. Este documento es la fuente del estado fork.15 hasta la prueba amplia; las notas de release se redactan después de ella, con lo que demuestre.

## Experimento ventana libre (spec previa, sin código)

Pregunta: ¿puede una ventana freeform mantenerse libre y usable sin que el dock la reordene, la oculte o le robe foco al conmutar workspace?
Éxito: ventana visible y enfocable tras conmutar ida y vuelta, sin tarea atrapada.
Muerte: si moveTaskToBack solo reordena la pila o deja tareas atrapadas, el experimento se cierra y F11 queda como filtro de dock, declarado así.
Sin spec aprobada no se toca código.

## Checklist prueba amplia (pasa/falla por ítem, Shizuku on/off)

1. Base: todo apagado = fork.14; update encima sin perder ajustes.
2. Auto-hide: oculta a los 3 s sin cambiar pin; reaparece por borde; no oculta con menús/diálogos; interacción resetea.
3. F11: Alt+1..4 y botón ciclan; con Shizuku la ventana desaparece y vuelve; sin Shizuku degrada a filtro declarado; reinicio sin tareas atrapadas.
4. Alt+Tab: gana al sistema; Tab/Shift+Tab wrap; soltar Alt confirma; Esc cancela; respeta filtro F11.
5. F10: abre/cierra; puntero, clic izq./der., scroll; sin Shizuku «no disponible» sin inyectar; confirmar display donde actúa.
6. Cruces: auto-hide+menús, trackpad+dock, F11+Alt+Tab+auto-hide, desconectar monitor con workspaces activos.
