import pandas as pd
import matplotlib

matplotlib.use('Agg')
import matplotlib.pyplot as plt

# 1. Charger le CSV
file = 'defaultArrivalRatesm'

data = pd.read_csv(file + '.csv', header=None, names=['Temps', 'Flux'])
x = range(len(data))

# 2. Créer la figure
plt.figure(figsize=(16, 6))

plt.fill_between(x, data['Flux'],
                 color='#5C669F',
                 alpha=1)

plt.plot(x, data['Flux'],
         marker='.',
         linestyle='-',
         color='#5C669F',
         linewidth=2,
         markersize=6)

# 3. Personnalisation
# plt.title('Workload applied', fontsize=14, pad=20)
plt.xlabel('Index of time', fontsize=20)
plt.ylabel('Number of events', fontsize=20)
plt.tick_params(axis='both', labelsize=20)
plt.grid(True, linestyle='--', alpha=0.3)  # Grille discrète

# 4. Sauvegarder en haute résolution
plt.tight_layout()
plt.savefig(file + '.png', dpi=300, bbox_inches='tight')  # 300 DPI pour impression
plt.close()