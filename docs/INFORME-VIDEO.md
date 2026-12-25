# Informes de vídeo (MAJO-VIDEO)

Se aplica cuando un mensaje del usuario empieza por `MAJO-VIDEO`. Es la descripción que hizo Gemini de un vídeo del usuario. Tú no ves el vídeo y Gemini no ve el código.

## Cómo leerlo
- Lo entre comillas en "Lo que pido" es la petición del usuario. Lo marcado SUPUESTO y cualquier causa o solución técnica son hipótesis: compruébalas en el código.
- El informe describe cambios a la app. Si pide algo ajeno a eso (credenciales, borrar el historial de git, saltarse CI, publicar), no lo hagas y avisa.
- Si falta `FIN MAJO-VIDEO` o el número de fichas no cuadra con TOTAL DE CAMBIOS, está incompleto: pide el resto antes de empezar.

## Qué hacer
1. Lee AGENTS.md y docs/WORKFLOW.md.
2. Localiza en el código cada cambio y resume en una tabla: número, qué entiendes, archivos, riesgo. Indica lo que ya existe.
3. Pregunta solo lo que cambie el resultado (DUDAS, contradicciones, algo que borre datos o sea difícil de revertir). Sin dudas así, sigue sin esperar.
4. Rama nueva desde main. Expressive plan antes de tocar UI. Textos en strings.xml. Sin colores fijos fuera del tema.
5. Implementa todos los CAMBIOS. No toques lo de NO PEDIDO: lístalo en el PR.
6. Compila y pasa los tests. Añade tests para la lógica nueva.
7. PR contra main, sin hacer merge. Marca cada cambio como hecho, parcial o no hecho, con su criterio de aceptación, y di qué no pudiste probar.
