# Script for the AI / ML teacher

**Goal:** show five different AI techniques, all used for a real decision, and mostly written by us in Java (no ML library).

Do the 5-minute demo first ([01-demo-script.md](01-demo-script.md)), then explain this part (about 6–8 minutes).

## 1. Forecasting with ridge regression (2 min)
Page: **AI & forecasts**. Code: `ai/RidgeRegression.java`, `ai/FeatureBuilder.java`, `ai/ModelTrainer.java`.
> "We predict demand, solar and wind for the next 12 hours. The model is **ridge regression**: linear
> regression with an L2 penalty, solved with the normal equations `(XᵀX + λI) w = Xᵀy`.
> We wrote the matrix solving ourselves in `LinearSystem.java`."

- **Features:** hour of day encoded as sine and cosine (so 23:00 is close to 00:00), weather, building mix.
- **Training data:** about 720 simulated hours. Features are standardised (mean 0, spread 1) so λ treats them fairly.
- **Why ridge and not plain regression?** "The penalty keeps the weights small, so the model does not over-fit noise."
- **Accuracy:** "The page shows the mean absolute error, about 3–4 kW on demand that is around 135 kW in the evening."
- The forecast feeds the **advisor** (`ai/Advisor.java`), which turns "shortage at 19:00" into
  "charge the battery before 18:00" or "move the factory shift earlier". That is the step from prediction to decision.

## 2. Anomaly detection (45 s)
Code: `ai/AnomalyDetector.java`.
> "After each hour we compare real demand with what the model expected. If the difference is more than 15 kW
> **and** more than 20% of the expected value, we raise an 'unusual demand' alert, for example a fault, a meter
> problem or an unplanned machine. Using both thresholds avoids false alarms at night when demand is small.
> It also warns once when the forecast shows a shortage within the next 3 hours."
Show an alert on the **Alerts** page if one exists.

## 3. Monte Carlo simulation (1.5 min)
Page: **Simulation lab → Run simulation**. Code: `sim/MonteCarloRunner.java`, `sim/Scenario.java`, `sim/WeatherMix.java`.
> "One sunny day proves nothing. We run hundreds of random weeks. Weather follows a **Markov chain**
> (tomorrow depends on today), demand gets random noise, and equipment breaks down at random.
> Both controllers see exactly the same random weeks, which is fair (common random numbers)."

- **LOLP** (loss of load probability) = share of hours with any power cut.
- Results show mean, 5th and 95th percentile cost, a histogram and outage hours per building.
- **Honest finding (good to mention):** "Our controller does not magically create energy. The village is too small for its
  evening demand, so both controllers have cuts. Ours decides *who* is cut: the hospital is dark far fewer hours."

## 4. Genetic algorithm optimisation (1.5 min)
Page: **Simulation lab → Find best design**. Code: `sim/GeneticAlgorithm.java`, `sim/DesignEvaluator.java`, `sim/ParetoFront.java`.
> "The genetic algorithm searches for the best sizes of solar, battery and diesel."
- **Chromosome:** (solar kW, battery kWh, diesel kW).
- **Fitness:** yearly equipment cost + fuel cost + a penalty for every kWh not supplied (much bigger for the hospital).
  Each candidate is scored by a short Monte Carlo.
- **Operators:** tournament selection, crossover, mutation, elitism (the best always survive).
- **Charts:** the convergence curve (fitness improving per generation) and the **Pareto front** (cost vs reliability trade-off).
- We also have **simulated annealing** behind the same interface, to compare search methods.

## 5. LLM chatbot with grounding (1 min)
Button: **Ask the grid**. Code: `assistant/GroundingBuilder.java`, `assistant/GeminiClient.java`.
> "A language model alone does not know our grid. Before each question we put the live state, this hour's
> decisions, the forecast and a glossary into the prompt. That is **grounding** (the idea behind RAG), so it
> answers about *this* grid and does not make things up."
- **Three providers in a chain (Chain of Responsibility):** Groq (cloud, answers in ~2 s), then Google Gemini, then a
  **local model** (Llama 3.2 3B via Ollama on the laptop's RTX 3050), which works with no internet. If one fails, the next answers.
- Inside each provider, if a model is retired or busy, the server asks for the model list and tries the next one by itself.
- Voice: click the microphone to speak; replies can be read aloud (browser speech API).

## 6. Search and rules in the controller (30 s)
> "The hourly controller itself is a **greedy algorithm**: priority-ordered knapsack-style allocation, then merit order.
> It also has a **look-ahead**: it estimates how much battery the coming night needs and keeps that reserve,
> planning cautiously as if a sunny sky could turn cloudy."

## Likely questions
| Question | Answer |
|---|---|
| Why not a neural network? | Small, tabular data; ridge regression is explainable, fast, and accurate enough (MAE ~4 kW). |
| How do you prevent over-fitting? | The L2 penalty λ, standardised features, and testing error on hours the model did not train on. |
| Is the GA guaranteed to find the best design? | No, it is a heuristic. Elitism keeps the best found so far, and the convergence chart shows it settles. |
| Why Monte Carlo instead of one simulation? | Weather and failures are random; we need the average *and* the risk (percentiles, LOLP). |
| Does the chatbot make things up? | It is told to use only the grid facts we send it; that greatly reduces made-up answers. |
