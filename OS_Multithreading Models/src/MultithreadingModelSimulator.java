import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.ArrayList;
import java.util.Objects;
import java.util.stream.Collectors;
public class MultithreadingModelSimulator extends JFrame {
    private enum Model {
        MANY_TO_ONE, ONE_TO_ONE, MANY_TO_MANY
    }
    private static class SimThread {
        private static int userCounter = 1;
        private static int kernelCounter = 1;
        final String id;
        final boolean isKernel;
        Rectangle bounds;
        boolean isBlocked = false;
        SimThread mappedTo = null; // For U-Thread -> K-Thread mapping
        SimThread(boolean isKernel, int x, int y) {
            this.isKernel = isKernel;
            this.id = isKernel ? "K" + kernelCounter++ : "U" + userCounter++;
            this.bounds = new Rectangle(x, y, 60, 30);
        }
        public static void resetCounters() {
            userCounter = 1;
            kernelCounter = 1;
        }
        public void draw(Graphics g) {
            if (isBlocked) {
                g.setColor(Color.RED);
            } else if (isKernel) {
                g.setColor(Color.BLUE);
            } else {
                if (mappedTo != null && mappedTo.isBlocked && !this.isBlocked) {
                    g.setColor(Color.ORANGE);
                } else {
                    g.setColor(Color.GREEN);
                }
            }
            g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
            g.setColor(Color.WHITE);
            g.drawString(id, bounds.x + 20, bounds.y + 20);
            g.setColor(Color.BLACK);
            g.drawRect(bounds.x, bounds.y, bounds.width, bounds.height);
        }
    }
    private class DrawingPanel extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2d = (Graphics2D) g;
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // Draw labels for User and Kernel space
            g.drawString("User Space", 50, 20);
            g.drawString("Kernel Space", getWidth() - 150, 20);
            g.drawLine(getWidth() / 2, 0, getWidth() / 2, getHeight());
            userThreads.forEach(t -> t.draw(g));
            kernelThreads.forEach(t -> t.draw(g));
            g.setColor(Color.DARK_GRAY);
            for (SimThread uThread : userThreads) {
                if (uThread.mappedTo != null) {
                    Point p1 = new Point(uThread.bounds.x + uThread.bounds.width, uThread.bounds.y + uThread.bounds.height / 2);
                    Point p2 = new Point(uThread.mappedTo.bounds.x, uThread.mappedTo.bounds.y + uThread.mappedTo.bounds.height / 2);
                    g2d.drawLine(p1.x, p1.y, p2.x, p2.y);
                }
            }
        }
    }
    private Model currentModel = Model.MANY_TO_ONE;
    private final List<SimThread> userThreads = new ArrayList<>();
    private final List<SimThread> kernelThreads = new ArrayList<>();
    private final DrawingPanel drawingPanel;
    private final JButton addKernelThreadButton;
    public MultithreadingModelSimulator() {
        setTitle("Multithreading Model Simulator");
        setSize(800, 500);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        JPanel controlPanel = new JPanel();
        JRadioButton manyToOne = new JRadioButton("Many-to-One", true);
        JRadioButton oneToOne = new JRadioButton("One-to-One");
        JRadioButton manyToMany = new JRadioButton("Many-to-Many");
        ButtonGroup modelGroup = new ButtonGroup();
        modelGroup.add(manyToOne);
        modelGroup.add(oneToOne);
        modelGroup.add(manyToMany);
        ActionListener modelListener = e -> {
            resetSimulation();
            if (manyToOne.isSelected()) currentModel = Model.MANY_TO_ONE;
            if (oneToOne.isSelected()) currentModel = Model.ONE_TO_ONE;
            if (manyToMany.isSelected()) currentModel = Model.MANY_TO_MANY;
            updateUIState();
        };
        manyToOne.addActionListener(modelListener);
        oneToOne.addActionListener(modelListener);
        manyToMany.addActionListener(modelListener);
        JButton addUserThreadButton = new JButton("Add User Thread");
        addUserThreadButton.addActionListener(e -> addUserThread());
        addKernelThreadButton = new JButton("Add Kernel Thread");
        addKernelThreadButton.addActionListener(e -> addKernelThread());
        JButton resetButton = new JButton("Reset");
        resetButton.addActionListener(e -> resetSimulation());
        controlPanel.add(new JLabel("Model:"));
        controlPanel.add(manyToOne);
        controlPanel.add(oneToOne);
        controlPanel.add(manyToMany);
        controlPanel.add(addUserThreadButton);
        controlPanel.add(addKernelThreadButton);
        controlPanel.add(resetButton);
        add(controlPanel, BorderLayout.NORTH);
        drawingPanel = new DrawingPanel();
        drawingPanel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                handleMouseClick(e.getPoint());
            }
        });
        add(drawingPanel, BorderLayout.CENTER);
        updateUIState();
        setLocationRelativeTo(null);
    }
    private void addUserThread() {
        int x = 50;
        int y = 50 + userThreads.size() * 40;
        SimThread newUserThread = new SimThread(false, x, y);
        userThreads.add(newUserThread);
        mapThreads();
        drawingPanel.repaint();
    }
    private void addKernelThread() {
        if (currentModel == Model.MANY_TO_ONE && !kernelThreads.isEmpty()) return;
        if (currentModel == Model.ONE_TO_ONE) return;
        int x = drawingPanel.getWidth() - 150;
        int y = 50 + kernelThreads.size() * 40;
        kernelThreads.add(new SimThread(true, x, y));
        mapThreads();
        drawingPanel.repaint();
    }
    private void handleMouseClick(Point p) {
        for (SimThread uThread : userThreads) {
            if (uThread.bounds.contains(p)) {
                uThread.isBlocked = !uThread.isBlocked;
                if (uThread.mappedTo != null) {
                    boolean isKernelThreadBlocked = userThreads.stream()
                            .filter(ut -> ut.mappedTo == uThread.mappedTo)
                            .anyMatch(ut -> ut.isBlocked);
                    uThread.mappedTo.isBlocked = isKernelThreadBlocked;
                }

                mapThreads(); // Remap if necessary (for Many-to-Many)
                drawingPanel.repaint();
                return;
            }
        }
    }

    private void mapThreads() {
        switch (currentModel) {
            case MANY_TO_ONE:
                if (kernelThreads.isEmpty()) {
                    addKernelThread(); // Auto-add the single kernel thread
                }
                SimThread singleKernelThread = kernelThreads.get(0);
                userThreads.forEach(ut -> ut.mappedTo = singleKernelThread);
                break;

            case ONE_TO_ONE:
                // Ensure there's a 1-to-1 mapping
                while (kernelThreads.size() < userThreads.size()) {
                    int x = drawingPanel.getWidth() - 150;
                    int y = 50 + kernelThreads.size() * 40;
                    kernelThreads.add(new SimThread(true, x, y));
                }
                for (int i = 0; i < userThreads.size(); i++) {
                    userThreads.get(i).mappedTo = kernelThreads.get(i);
                }
                break;

            case MANY_TO_MANY:
                // Get available (non-blocked) kernel threads
                List<SimThread> availableKThreads = kernelThreads.stream()
                        .filter(kt -> !kt.isBlocked)
                        .collect(Collectors.toList());

                // Assign unmapped or re-assignable user threads to available kernel threads
                int kThreadIndex = 0;
                for (SimThread uThread : userThreads) {
                    if (!uThread.isBlocked && (uThread.mappedTo == null || uThread.mappedTo.isBlocked)) {
                        if (!availableKThreads.isEmpty()) {
                            uThread.mappedTo = availableKThreads.get(kThreadIndex % availableKThreads.size());
                            kThreadIndex++;
                        } else {
                            uThread.mappedTo = null; // No available kernel thread
                        }
                    }
                }
                break;
        }
    }

    private void resetSimulation() {
        userThreads.clear();
        kernelThreads.clear();
        SimThread.resetCounters();
        mapThreads();
        drawingPanel.repaint();
    }

    private void updateUIState() {
        switch (currentModel) {
            case MANY_TO_ONE:
                addKernelThreadButton.setEnabled(false);
                break;
            case ONE_TO_ONE:
                addKernelThreadButton.setEnabled(false);
                break;
            case MANY_TO_MANY:
                addKernelThreadButton.setEnabled(true);
                break;
        }
        resetSimulation();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            new MultithreadingModelSimulator().setVisible(true);
        });
    }
}